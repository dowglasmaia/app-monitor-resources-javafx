package br.dev.dowglas.monitor.modules.jvm.domain;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.ResourceSample;

/** The Monitor's own JVM: heap, garbage collection, threads and process CPU. */
public record JvmSample(double heapUsedBytes,
                        double heapCommittedBytes,
                        double heapMaxBytes,
                        long gcCount,
                        long gcMillis,
                        int threads,
                        double processCpuPercent,
                        String collectors) implements ResourceSample {

    @Override
    public ResourceKind kind() {
        return ResourceKind.JVM;
    }

    @Override
    public double percent() {
        return Metric.ABSENT;
    }
}
