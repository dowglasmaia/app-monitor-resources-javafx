package br.dev.dowglas.monitor.modules.gpu.domain;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.ResourceSample;

/** GPU reading plus static info and which source delivered it. */
public record GpuSample(GpuReading reading, GpuStatic info, String source) implements ResourceSample {

    @Override
    public ResourceKind kind() {
        return ResourceKind.GPU;
    }

    @Override
    public double percent() {
        return reading.usagePercent();
    }

    @Override
    public double temperature() {
        return reading.temperatureC();
    }

    /** Total VRAM from the live source, else from static info. */
    public double vramTotalBytes() {
        return Metric.isPresent(reading.vramTotalBytes()) ? reading.vramTotalBytes() : info.vramBytes();
    }

    public double vramPercent() {
        return Metric.percentOf(reading.vramUsedBytes(), vramTotalBytes());
    }
}
