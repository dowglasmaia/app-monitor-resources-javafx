package br.dev.dowglas.monitor.modules.gpu.collector;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.platform.LineStreamProcess;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuReading;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** NVIDIA fallback: {@code nvidia-smi} in loop mode, one CSV line per second. */
public final class NvidiaSmiGpuProvider implements GpuProvider {

    private static final double MIB = 1024d * 1024;
    private static final long MAX_AGE_NANOS = 5_000_000_000L;
    private static final List<Path> CANDIDATES = List.of(
            Path.of("C:\\Windows\\System32\\nvidia-smi.exe"),
            Path.of("C:\\Program Files\\NVIDIA Corporation\\NVSMI\\nvidia-smi.exe"),
            Path.of("/usr/bin/nvidia-smi"));

    private LineStreamProcess process;
    private volatile GpuReading latest = GpuReading.EMPTY;
    private volatile long latestNanos;
    private boolean missing;

    @Override
    public String name() {
        return "nvidia-smi";
    }

    @Override
    public void start() {
        Path exe = CANDIDATES.stream().filter(Files::isRegularFile).findFirst().orElse(null);
        if (exe == null) {
            missing = true;
            return;
        }
        process = new LineStreamProcess("nvidia-smi", List.of(exe.toString(),
                "--query-gpu=utilization.gpu,memory.used,memory.total,temperature.gpu,power.draw",
                "--format=csv,noheader,nounits", "-lms", "1000"), line -> {
                    GpuReading r = parse(line);
                    if (r != null) {
                        latest = r;
                        latestNanos = System.nanoTime();
                    }
                });
        process.start();
    }

    /** Parses "45, 5800, 8192, 71, 218.50"; "[N/A]" fields become absent. */
    public static GpuReading parse(String line) {
        String[] f = line.split(",");
        if (f.length < 5) {
            return null;
        }
        return new GpuReading(num(f[0]), num(f[1]) * MIB, num(f[2]) * MIB, Metric.positiveOrAbsent(num(f[3])), num(f[4]));
    }

    private static double num(String s) {
        try {
            return Double.parseDouble(s.strip());
        } catch (NumberFormatException e) {
            return Metric.ABSENT;
        }
    }

    @Override
    public GpuReading read() {
        return System.nanoTime() - latestNanos > MAX_AGE_NANOS ? GpuReading.EMPTY : latest;
    }

    @Override
    public boolean isDead() {
        if (missing) {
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
