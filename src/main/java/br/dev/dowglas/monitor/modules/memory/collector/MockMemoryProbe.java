package br.dev.dowglas.monitor.modules.memory.collector;

import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.modules.memory.domain.MemorySample;
import br.dev.dowglas.monitor.modules.memory.domain.MemoryStatic;

/** 32 GB DDR4 machine at ~57% use (template values). */
public final class MockMemoryProbe implements ResourceProbe {

    private static final double GB = 1024d * 1024 * 1024;
    private static final MemoryStatic INFO = new MemoryStatic(32 * GB, 2400, 3, 4, "DDR4", "DIMM");
    private long tick;

    @Override
    public ResourceSample sample() {
        tick++;
        double total = 32 * GB - 209 * 1024d * 1024;
        double used = (18.4 + Math.sin(tick / 20.0) * 0.3) * GB;
        double cache = 6.1 * GB;
        return MemorySample.of(total, total - used, cache, INFO);
    }
}
