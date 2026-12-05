package br.dev.dowglas.monitor.testing;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.domain.Snapshot;

/** Minimal sample for core tests (no module classes). */
public record TestSample(ResourceKind kind, double percent, double temperature) implements ResourceSample {

    public static TestSample of(ResourceKind kind, double percent) {
        return new TestSample(kind, percent, Double.NaN);
    }

    public static Snapshot snapshot(long millis, TestSample... samples) {
        Snapshot.Builder b = Snapshot.builder(millis);
        for (TestSample s : samples) {
            b.put(s);
        }
        return b.build();
    }
}
