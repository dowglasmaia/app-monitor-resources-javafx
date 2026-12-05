package br.dev.dowglas.monitor.core.sampling;

import br.dev.dowglas.monitor.core.domain.Snapshot;

/** Receives each snapshot from the sampler thread. */
@FunctionalInterface
public interface SnapshotPublisher {
    void publish(Snapshot snapshot);
}
