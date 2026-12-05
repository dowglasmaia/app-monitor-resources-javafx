package br.dev.dowglas.monitor.modules.gpu.collector;

import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuReading;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuSample;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuStatic;

import java.util.Random;

/** GPU under game load (~91%), above the default 85% limit, as in the template. */
public final class MockGpuProbe implements ResourceProbe {

    private static final double GB = 1024d * 1024 * 1024;
    private static final GpuStatic INFO = new GpuStatic("NVIDIA GeForce RTX 3070", 8 * GB, "560.94");

    private final Random random = new Random(3);
    private long tick;

    @Override
    public ResourceSample sample() {
        tick++;
        double ramp = Math.min(1, tick / 40.0);
        double usage = 20 + ramp * 71 + random.nextGaussian() * 1.5;
        double vram = (2.2 + ramp * 3.6) * GB;
        return new GpuSample(new GpuReading(Math.max(0, Math.min(100, usage)), vram, 8 * GB,
                45 + ramp * 26, 60 + ramp * 158), INFO, "simulação");
    }
}
