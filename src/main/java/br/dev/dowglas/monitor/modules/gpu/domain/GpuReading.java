package br.dev.dowglas.monitor.modules.gpu.domain;

import br.dev.dowglas.monitor.core.domain.Metric;

/** Live GPU values from one source; any field may be absent (NaN). */
public record GpuReading(double usagePercent, double vramUsedBytes, double vramTotalBytes, double temperatureC, double powerW) {

    public static final GpuReading EMPTY = new GpuReading(Metric.ABSENT, Metric.ABSENT, Metric.ABSENT, Metric.ABSENT, Metric.ABSENT);

    /** Keeps this reading's values and fills absent fields from {@code fallback}. */
    public GpuReading orElse(GpuReading fallback) {
        return new GpuReading(
                pick(usagePercent, fallback.usagePercent),
                pick(vramUsedBytes, fallback.vramUsedBytes),
                pick(vramTotalBytes, fallback.vramTotalBytes),
                pick(temperatureC, fallback.temperatureC),
                pick(powerW, fallback.powerW));
    }

    public boolean hasAny() {
        return Metric.isPresent(usagePercent) || Metric.isPresent(vramUsedBytes) || Metric.isPresent(temperatureC)
                || Metric.isPresent(powerW);
    }

    private static double pick(double primary, double fallback) {
        return Double.isNaN(primary) ? fallback : primary;
    }
}
