package br.dev.dowglas.monitor.core.domain;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** Immutable set of samples taken in one tick. */
public final class Snapshot {

    private final long epochMillis;
    private final Map<ResourceKind, ResourceSample> samples;

    private Snapshot(long epochMillis, EnumMap<ResourceKind, ResourceSample> samples) {
        this.epochMillis = epochMillis;
        this.samples = Collections.unmodifiableMap(samples);
    }

    public static Builder builder(long epochMillis) {
        return new Builder(epochMillis);
    }

    public long epochMillis() {
        return epochMillis;
    }

    public Map<ResourceKind, ResourceSample> samples() {
        return samples;
    }

    public ResourceSample get(ResourceKind kind) {
        return samples.get(kind);
    }

    /** Typed access; returns {@code null} when the resource was not sampled. */
    public <T extends ResourceSample> T get(ResourceKind kind, Class<T> type) {
        ResourceSample sample = samples.get(kind);
        return type.isInstance(sample) ? type.cast(sample) : null;
    }

    public double percent(ResourceKind kind) {
        ResourceSample sample = samples.get(kind);
        return sample == null ? Metric.ABSENT : sample.percent();
    }

    public double peakLoad(ResourceKind kind) {
        ResourceSample sample = samples.get(kind);
        return sample == null ? Metric.ABSENT : sample.peakLoad();
    }

    public double temperature(ResourceKind kind) {
        ResourceSample sample = samples.get(kind);
        return sample == null ? Metric.ABSENT : sample.temperature();
    }

    public static final class Builder {
        private final long epochMillis;
        private final EnumMap<ResourceKind, ResourceSample> samples = new EnumMap<>(ResourceKind.class);

        private Builder(long epochMillis) {
            this.epochMillis = epochMillis;
        }

        public Builder put(ResourceSample sample) {
            if (sample != null) {
                samples.put(sample.kind(), sample);
            }
            return this;
        }

        public Snapshot build() {
            return new Snapshot(epochMillis, samples);
        }
    }
}
