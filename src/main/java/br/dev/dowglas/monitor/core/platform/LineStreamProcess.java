package br.dev.dowglas.monitor.core.platform;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PushbackInputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Supervises a long-running command whose stdout is consumed line by line (sensor bridges,
 * PresentMon, nvidia-smi). Reading happens on a virtual thread; when the process dies it is
 * restarted with exponential backoff (1 s .. 30 s). Gives up after repeated quick failures.
 * Detects a UTF-16 byte order mark (PresentMon writes UTF-16 when redirected).
 */
public final class LineStreamProcess implements AutoCloseable {

    public enum State { NEW, RUNNING, BACKOFF, FAILED, UNAVAILABLE, CLOSED }

    private static final Logger log = LoggerFactory.getLogger(LineStreamProcess.class);
    private static final long MIN_BACKOFF_MS = 1_000;
    private static final long MAX_BACKOFF_MS = 30_000;
    private static final long QUICK_FAILURE_MS = 5_000;
    private static final int MAX_QUICK_FAILURES = 5;

    private final String name;
    private final List<String> command;
    private final Consumer<String> onLine;
    private final Consumer<String> onStderr;

    private volatile State state = State.NEW;
    private volatile Process process;
    private volatile long lastLineNanos;
    private volatile String lastError = "";
    private Thread supervisor;

    public LineStreamProcess(String name, List<String> command, Consumer<String> onLine) {
        this(name, command, onLine, line -> { });
    }

    public LineStreamProcess(String name, List<String> command, Consumer<String> onLine, Consumer<String> onStderr) {
        this.name = name;
        this.command = List.copyOf(command);
        this.onLine = onLine;
        this.onStderr = onStderr;
    }

    public synchronized void start() {
        if (state != State.NEW) {
            return;
        }
        Path exe = Path.of(command.get(0));
        if (exe.isAbsolute() && !Files.isRegularFile(exe)) {
            fail(State.UNAVAILABLE, "executável não encontrado: " + exe);
            return;
        }
        state = State.RUNNING;
        supervisor = Thread.ofVirtual().name(name + "-supervisor").start(this::superviseLoop);
    }

    private void superviseLoop() {
        long backoff = MIN_BACKOFF_MS;
        int quickFailures = 0;
        while (state != State.CLOSED) {
            long startedAt = System.nanoTime();
            try {
                runOnce();
            } catch (IOException e) {
                fail(State.UNAVAILABLE, e.getMessage());
                return;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            if (state == State.CLOSED) {
                return;
            }
            long livedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
            if (livedMs < QUICK_FAILURE_MS) {
                quickFailures++;
                if (quickFailures >= MAX_QUICK_FAILURES) {
                    fail(State.FAILED, "encerrou " + quickFailures + " vezes seguidas: " + lastError);
                    return;
                }
            } else {
                quickFailures = 0;
                backoff = MIN_BACKOFF_MS;
            }
            state = State.BACKOFF;
            log.debug("{} terminou; reiniciando em {} ms", name, backoff);
            try {
                Thread.sleep(backoff);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            backoff = Math.min(MAX_BACKOFF_MS, backoff * 2);
            if (state != State.CLOSED) {
                state = State.RUNNING;
            }
        }
    }

    private void runOnce() throws IOException, InterruptedException {
        Process p = new ProcessBuilder(command).redirectInput(ProcessBuilder.Redirect.PIPE).start();
        ChildProcessJob.assign(p); // dies with the Monitor even if the JVM is killed
        process = p;
        Thread errReader = Thread.ofVirtual().name(name + "-stderr").start(() -> pump(p.getErrorStream(), line -> {
            lastError = line;
            onStderr.accept(line);
        }));
        pump(p.getInputStream(), line -> {
            lastLineNanos = System.nanoTime();
            onLine.accept(line);
        });
        p.waitFor();
        errReader.join(500);
        if (state != State.CLOSED) {
            log.info("{} saiu com código {} {}", name, p.exitValue(), lastError.isBlank() ? "" : "(" + lastError + ")");
        }
    }

    private void pump(InputStream raw, Consumer<String> sink) {
        try (BufferedReader reader = new BufferedReader(openReader(raw))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = stripBom(line).strip();
                if (!trimmed.isEmpty()) {
                    try {
                        sink.accept(trimmed);
                    } catch (RuntimeException e) {
                        log.debug("{}: linha ignorada ({})", name, e.toString());
                    }
                }
            }
        } catch (IOException e) {
            // stream closed while shutting down
        }
    }

    /** Opens a reader honouring a UTF-16LE byte order mark; UTF-8 otherwise. */
    static Reader openReader(InputStream raw) throws IOException {
        PushbackInputStream in = new PushbackInputStream(raw, 2);
        byte[] bom = in.readNBytes(2);
        if (bom.length == 2 && (bom[0] & 0xFF) == 0xFF && (bom[1] & 0xFF) == 0xFE) {
            return new InputStreamReader(in, StandardCharsets.UTF_16LE);
        }
        if (bom.length > 0) {
            in.unread(bom);
        }
        return new InputStreamReader(in, StandardCharsets.UTF_8);
    }

    static String stripBom(String line) {
        return !line.isEmpty() && line.charAt(0) == '\uFEFF' ? line.substring(1) : line;
    }

    private void fail(State newState, String message) {
        lastError = message == null ? "" : message;
        state = newState;
        log.warn("{} indisponível: {}", name, lastError);
    }

    public State state() {
        return state;
    }

    public String lastError() {
        return lastError;
    }

    public boolean isRunning() {
        Process p = process;
        return state == State.RUNNING && p != null && p.isAlive();
    }

    /** Milliseconds since the last stdout line, or {@link Long#MAX_VALUE} if none yet. */
    public long millisSinceLastLine() {
        long last = lastLineNanos;
        return last == 0 ? Long.MAX_VALUE : TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - last);
    }

    @Override
    public void close() {
        State previous = state;
        state = State.CLOSED;
        Process p = process;
        if (p != null && p.isAlive()) {
            try {
                p.getOutputStream().close();
            } catch (IOException ignored) {
                // already closed
            }
            p.descendants().forEach(ProcessHandle::destroy);
            p.destroy();
            try {
                if (!p.waitFor(2, TimeUnit.SECONDS)) {
                    ProcessRunner.kill(p);
                    p.waitFor(1, TimeUnit.SECONDS);
                }
            } catch (InterruptedException e) {
                ProcessRunner.kill(p);
                Thread.currentThread().interrupt();
            }
        }
        if (supervisor != null) {
            supervisor.interrupt();
        }
        if (previous == State.RUNNING || previous == State.BACKOFF) {
            log.debug("{} encerrado", name);
        }
    }
}
