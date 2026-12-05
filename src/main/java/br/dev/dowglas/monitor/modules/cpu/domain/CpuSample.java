package br.dev.dowglas.monitor.modules.cpu.domain;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.ResourceSample;

/**
 * CPU reading. {@code threadLoads} (0..100 per logical processor) is owned by this sample and must
 * not be modified.
 */
public record CpuSample(double total,
                        double[] threadLoads,
                        double currentHz,
                        double temperatureC,
                        double packageWatts,
                        CpuStatic info) implements ResourceSample {

    @Override
    public ResourceKind kind() {
        return ResourceKind.CPU;
    }

    @Override
    public double percent() {
        return total;
    }

    @Override
    public double peakLoad() {
        double max = Metric.ABSENT;
        for (double v : threadLoads) {
            if (!Double.isNaN(v) && (Double.isNaN(max) || v > max)) {
                max = v;
            }
        }
        return max;
    }

    @Override
    public double temperature() {
        return temperatureC;
    }
}
