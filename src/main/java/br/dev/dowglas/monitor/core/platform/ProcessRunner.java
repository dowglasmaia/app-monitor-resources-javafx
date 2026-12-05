package br.dev.dowglas.monitor.core.platform;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Runs a short-lived command with a hard timeout; the process (and children) is killed on timeout. */
public final class ProcessRunner {

    public record Result(int exitCode, String stdout, boolean timedOut) {
        public boolean ok() {
            return !timedOut && exitCode == 0;
        }
    }

    private ProcessRunner() {
    }

    public static Result run(List<String> command, Duration timeout) throws IOException {
        return run(command, timeout, Charset.defaultCharset());
    }

    public static Result run(List<String> command, Duration timeout, Charset charset) throws IOException {
        Process process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .start();
        process.getOutputStream().close(); // no input: a child waiting on stdin gets EOF at once
        ChildProcessJob.assign(process);
        // Drain output on a virtual thread so a chatty process never blocks on a full pipe.
        CompletableFuture<String> output = new CompletableFuture<>();
        Thread.ofVirtual().name("proc-out-" + process.pid()).start(() -> {
            try (InputStream in = process.getInputStream()) {
                output.complete(new String(in.readAllBytes(), charset));
            } catch (IOException e) {
                output.complete("");
            }
        });
        try {
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                kill(process);
                return new Result(-1, "", true);
            }
            String out = output.get(1, TimeUnit.SECONDS);
            return new Result(process.exitValue(), out, false);
        } catch (InterruptedException e) {
            kill(process);
            Thread.currentThread().interrupt();
            return new Result(-1, "", true);
        } catch (ExecutionException | TimeoutException e) {
            return new Result(process.exitValue(), "", false);
        }
    }

    static void kill(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
    }
}
