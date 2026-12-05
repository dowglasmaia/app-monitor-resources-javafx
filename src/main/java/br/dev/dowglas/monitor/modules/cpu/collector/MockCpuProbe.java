package br.dev.dowglas.monitor.modules.cpu.collector;

import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.modules.cpu.domain.CpuSample;
import br.dev.dowglas.monitor.modules.cpu.domain.CpuStatic;

import java.util.Random;

/** Deterministic CPU series resembling the template (demo mode and UI tests). */
public final class MockCpuProbe implements ResourceProbe {

    static final CpuStatic INFO = new CpuStatic("AMD Ryzen 7 5700G", 8, 16, 3.80e9, 4L * 1024 * 1024, 16L * 1024 * 1024);
    private static final double[] BASE = {62, 58, 35, 31, 41, 38, 28, 24, 55, 50, 30, 26, 88, 91, 34, 29};

    private final Random random = new Random(42);
    private long tick;

    @Override
    public ResourceSample sample() {
        tick++;
        double wave = Math.sin(tick / 9.0) * 6;
        double[] loads = new double[BASE.length];
        double sum = 0;
        for (int i = 0; i < loads.length; i++) {
            loads[i] = Math.max(0, Math.min(100, BASE[i] + wave + random.nextGaussian() * 3));
            sum += loads[i];
        }
        double total = sum / loads.length;
        double ghz = 4.29 + Math.sin(tick / 5.0) * 0.04;
        return new CpuSample(total, loads, ghz * 1e9, 62 + Math.sin(tick / 15.0) * 2, 65, INFO);
    }
}
