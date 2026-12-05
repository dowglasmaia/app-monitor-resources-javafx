package br.dev.dowglas.monitor.modules.fps.collector;

import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.core.platform.LineStreamProcess;
import br.dev.dowglas.monitor.core.platform.Os;
import br.dev.dowglas.monitor.modules.fps.domain.FpsSample;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.ptr.IntByReference;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * FPS through a long-running PresentMon (ETW) with minimal tracking (no display/GPU/input), its
 * CSV read on a virtual thread into a {@link FrameAggregator}. The tick only asks the aggregator.
 */
public final class PresentMonFpsProbe implements ResourceProbe {

    private static final long STARTING_NANOS = 4_000_000_000L;

    private final ProbeContext context;
    private final PresentMonCsvParser parser = new PresentMonCsvParser();
    private final FrameAggregator aggregator = new FrameAggregator(ProcessHandle.current().pid());
    private final IntByReference pidRef = new IntByReference();
    private LineStreamProcess process;
    private long startedNanos;
    private boolean unavailable;

    public PresentMonFpsProbe(ProbeContext context) {
        this.context = context;
    }

    @Override
    public void start() {
        Path exe = context.paths().presentMon();
        if (!Os.isWindows() || !Files.isRegularFile(exe)) {
            unavailable = true;
            return;
        }
        List<String> cmd = new ArrayList<>(List.of(exe.toString(),
                "--output_stdout", "--no_console_stats", "--stop_existing_session",
                "--session_name", "MonitorDeRecursos", "--v2_metrics",
                "--no_track_input", "--no_track_display", "--no_track_gpu"));
        for (String name : List.of("dwm.exe", "explorer.exe", "chrome.exe", "msedge.exe", "firefox.exe")) {
            cmd.add("--exclude");
            cmd.add(name);
        }
        process = new LineStreamProcess("presentmon", cmd, line -> {
            PresentMonCsvParser.Frame f = parser.accept(line);
            if (f != null) {
                aggregator.onFrame(f, System.nanoTime());
            }
        });
        startedNanos = System.nanoTime();
        process.start();
    }

    @Override
    public ResourceSample sample() {
        if (unavailable) {
            return FpsSample.none(FpsSample.Status.UNAVAILABLE);
        }
        LineStreamProcess.State state = process.state();
        if (state == LineStreamProcess.State.FAILED || state == LineStreamProcess.State.UNAVAILABLE) {
            String err = process.lastError().toLowerCase(Locale.ROOT);
            boolean privileges = err.contains("elevat") || err.contains("privil") || err.contains("access")
                    || err.contains("performance log");
            return FpsSample.none(privileges ? FpsSample.Status.NEEDS_ADMIN : FpsSample.Status.UNAVAILABLE);
        }
        long now = System.nanoTime();
        FpsSample game = aggregator.select(foregroundPid(), now);
        if (game != null) {
            return game;
        }
        return FpsSample.none(now - startedNanos < STARTING_NANOS ? FpsSample.Status.STARTING : FpsSample.Status.NO_GAME);
    }

    private long foregroundPid() {
        WinDef.HWND hwnd = User32.INSTANCE.GetForegroundWindow();
        if (hwnd == null) {
            return -1;
        }
        User32.INSTANCE.GetWindowThreadProcessId(hwnd, pidRef);
        return pidRef.getValue();
    }

    @Override
    public void close() {
        if (process != null) {
            process.close();
        }
    }
}
