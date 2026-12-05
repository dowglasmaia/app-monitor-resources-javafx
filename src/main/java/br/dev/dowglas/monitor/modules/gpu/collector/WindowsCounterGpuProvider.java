package br.dev.dowglas.monitor.modules.gpu.collector;

import br.dev.dowglas.monitor.core.platform.LineStreamProcess;
import br.dev.dowglas.monitor.core.platform.Os;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuReading;

import java.util.List;

/**
 * Last-resort GPU source on Windows: {@code typeperf} streaming the GPU Engine and Adapter Memory
 * counters (usage and VRAM only; no temperature). It stops after 30 samples and the supervisor
 * restarts it, so per-process engine instances started later are picked up.
 */
public final class WindowsCounterGpuProvider implements GpuProvider {

    private static final long MAX_AGE_NANOS = 5_000_000_000L;

    private final TypeperfGpuParser parser = new TypeperfGpuParser();
    private LineStreamProcess process;
    private volatile GpuReading latest = GpuReading.EMPTY;
    private volatile long latestNanos;

    @Override
    public String name() {
        return "contadores do Windows";
    }

    @Override
    public void start() {
        if (!Os.isWindows()) {
            return;
        }
        process = new LineStreamProcess("typeperf-gpu", List.of("typeperf",
                "\\GPU Engine(*engtype_3D)\\Utilization Percentage",
                "\\GPU Adapter Memory(*)\\Dedicated Usage",
                "-si", "1", "-sc", "30"), line -> {
                    GpuReading r = parser.accept(line);
                    if (r != null) {
                        latest = r;
                        latestNanos = System.nanoTime();
                    }
                });
        process.start();
    }

    @Override
    public GpuReading read() {
        return System.nanoTime() - latestNanos > MAX_AGE_NANOS ? GpuReading.EMPTY : latest;
    }

    @Override
    public boolean isDead() {
        if (!Os.isWindows()) {
            return true;
        }
        LineStreamProcess p = process;
        return p != null && (p.state() == LineStreamProcess.State.FAILED || p.state() == LineStreamProcess.State.UNAVAILABLE);
    }

    @Override
    public void close() {
        if (process != null) {
            process.close();
        }
    }
}
