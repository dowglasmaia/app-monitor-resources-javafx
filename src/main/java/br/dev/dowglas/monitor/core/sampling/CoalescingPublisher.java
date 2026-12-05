package br.dev.dowglas.monitor.core.sampling;

import br.dev.dowglas.monitor.core.domain.Snapshot;

import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Hands snapshots to the UI with at most one pending task: if the UI has not consumed the previous
 * snapshot yet, the newer one replaces it instead of queueing (a slow UI never builds a backlog).
 * With {@code Platform::runLater} as executor this is exactly one {@code runLater} per consumed tick.
 */
public final class CoalescingPublisher implements SnapshotPublisher {

    private final Executor uiExecutor;
    private final Consumer<Snapshot> consumer;
    private final AtomicReference<Snapshot> pending = new AtomicReference<>();

    public CoalescingPublisher(Executor uiExecutor, Consumer<Snapshot> consumer) {
        this.uiExecutor = uiExecutor;
        this.consumer = consumer;
    }

    @Override
    public void publish(Snapshot snapshot) {
        if (pending.getAndSet(snapshot) == null) {
            uiExecutor.execute(this::drain);
        }
    }

    private void drain() {
        Snapshot latest = pending.getAndSet(null);
        if (latest != null) {
            consumer.accept(latest);
        }
    }
}
