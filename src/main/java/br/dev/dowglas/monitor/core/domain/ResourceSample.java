package br.dev.dowglas.monitor.core.domain;

/**
 * One immutable reading of a resource. Each module has its own record implementing this;
 * the shell only uses these generic accessors. Absent values are {@link Metric#ABSENT}.
 */
public interface ResourceSample {

    ResourceKind kind();

    /** Main usage in 0..100 (donut, card, alerts), or absent. */
    double percent();

    /** Highest partial load (e.g. busiest CPU thread), or absent. */
    default double peakLoad() {
        return Metric.ABSENT;
    }

    /** Temperature in °C, or absent. */
    default double temperature() {
        return Metric.ABSENT;
    }
}
