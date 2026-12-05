package br.dev.dowglas.monitor.core.platform.lhm;

import br.dev.dowglas.monitor.core.platform.AppPaths;
import br.dev.dowglas.monitor.core.platform.LineStreamProcess;
import br.dev.dowglas.monitor.core.platform.Os;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/**
 * Runs LibreHardwareMonitor through a long-lived PowerShell process ({@code lhm-bridge.ps1}) and
 * caches the latest {@link LhmFrame}. Shared by the CPU (temperature, power) and GPU modules.
 * Starts lazily on first {@link #start()}; safe to call from several modules.
 */
public final class LhmBridge implements AutoCloseable {

    public enum Status { DISABLED, STARTING, RUNNING, UNAVAILABLE, FAILED }

    private static final Logger log = LoggerFactory.getLogger(LhmBridge.class);
    private static final String SCRIPT_RESOURCE = "/lhm/lhm-bridge.ps1";
    private static final int BRIDGE_INTERVAL_MS = 1000;
    /** Frames older than this are ignored (sensor shows "—"). */
    public static final long MAX_AGE_MS = 5_000;

    private final AppPaths paths;
    private final LhmParser parser = new LhmParser();
    private volatile LhmFrame latest;
    private volatile long latestNanos;
    private LineStreamProcess process;
    private volatile String unavailableReason = "";

    public LhmBridge(AppPaths paths) {
        this.paths = paths;
    }

    public synchronized void start() {
        if (process != null || !unavailableReason.isEmpty()) {
            return;
        }
        if (!Os.isWindows()) {
            unavailableReason = "disponível apenas no Windows";
            return;
        }
        Path dll = paths.lhmDir().resolve("LibreHardwareMonitorLib.dll");
        if (!Files.isRegularFile(dll)) {
            unavailableReason = "LibreHardwareMonitor não encontrado em " + paths.lhmDir();
            log.warn("Sensores de temperatura indisponíveis: {}", unavailableReason);
            return;
        }
        try {
            Path script = extractScript();
            List<String> cmd = Arrays.asList(
                    "powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                    "-File", script.toString(),
                    "-LibDir", paths.lhmDir().toString(),
                    "-IntervalMs", Integer.toString(BRIDGE_INTERVAL_MS),
                    "-ParentPid", Long.toString(ProcessHandle.current().pid()));
            process = new LineStreamProcess("lhm-bridge", cmd, this::onLine);
            process.start();
            log.info("Ponte LibreHardwareMonitor iniciada");
        } catch (IOException e) {
            unavailableReason = "não foi possível preparar o script: " + e.getMessage();
            log.warn("Sensores de temperatura indisponíveis: {}", unavailableReason);
        }
    }

    private Path extractScript() throws IOException {
        Path target = paths.binDir().resolve("lhm-bridge.ps1");
        byte[] content;
        try (InputStream in = LhmBridge.class.getResourceAsStream(SCRIPT_RESOURCE)) {
            if (in == null) {
                throw new IOException("recurso ausente " + SCRIPT_RESOURCE);
            }
            content = in.readAllBytes();
        }
        Files.createDirectories(target.getParent());
        if (!Files.exists(target) || !Arrays.equals(Files.readAllBytes(target), content)) {
            Files.write(target, content);
        }
        return target;
    }

    void onLine(String line) {
        if (line.charAt(0) != '{') {
            return;
        }
        try {
            LhmFrame frame = parser.parse(line);
            if (latest == null) {
                // proof that the DLL loaded (the "iniciada" line only means the process started)
                log.info("Primeiro quadro do LibreHardwareMonitor: {} sensores (administrador: {})",
                        frame.readings().size(), frame.admin() ? "sim" : "não");
            }
            latest = frame;
            latestNanos = System.nanoTime();
        } catch (IOException e) {
            log.debug("Linha do LHM ignorada: {}", e.getMessage());
        }
    }

    /** Latest frame if fresh, otherwise {@code null}. Never blocks. */
    public LhmFrame latest() {
        LhmFrame frame = latest;
        if (frame == null || (System.nanoTime() - latestNanos) / 1_000_000 > MAX_AGE_MS) {
            return null;
        }
        return frame;
    }

    public Status status() {
        if (!unavailableReason.isEmpty()) {
            return Status.UNAVAILABLE;
        }
        LineStreamProcess p = process;
        if (p == null) {
            return Status.DISABLED;
        }
        return switch (p.state()) {
            case FAILED -> Status.FAILED;
            case UNAVAILABLE -> Status.UNAVAILABLE;
            default -> latest() != null ? Status.RUNNING : Status.STARTING;
        };
    }

    /** True when the bridge runs elevated (needed for CPU temperature on most boards). */
    public boolean isAdmin() {
        LhmFrame frame = latest;
        return frame != null && frame.admin();
    }

    @Override
    public synchronized void close() {
        if (process != null) {
            process.close();
        }
    }
}
