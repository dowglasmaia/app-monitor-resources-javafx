package br.dev.dowglas.monitor.core.sampling;

import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.domain.Snapshot;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Samples every probe on a single daemon platform thread ({@code monitor-sampler}) and publishes
 * one immutable {@link Snapshot} per tick. The interval can change at runtime (reschedules).
 * Never touches JavaFX: the {@link SnapshotPublisher} decides how the UI receives snapshots.
 */
public final class SamplingService implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(SamplingService.class);

    private final List<ResourceProbe> probes;
    private final SnapshotPublisher publisher;
    private final LongSupplier clock;
    private final ScheduledExecutorService executor;
    private final Map<Class<?>, Long> lastErrorLog = new HashMap<>();
    private ScheduledFuture<?> task;
    private int intervalMs;
    private volatile boolean closed;
    private long ticks;

    public SamplingService(List<ResourceProbe> probes, SnapshotPublisher publisher, int intervalMs) {
        this(probes, publisher, intervalMs, System::currentTimeMillis);
    }

    SamplingService(List<ResourceProbe> probes, SnapshotPublisher publisher, int intervalMs, LongSupplier clock) {
        this.probes = List.copyOf(probes);
        this.publisher = publisher;
        this.intervalMs = intervalMs;
        this.clock = clock;
        this.executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "monitor-sampler");
            t.setDaemon(true);
            t.setPriority(Thread.NORM_PRIORITY - 1);
            return t;
        });
    }

    /** Starts probes on the sampler thread, then ticks at the configured interval. */
    public synchronized void start() {
        executor.execute(() -> {
            for (ResourceProbe probe : probes) {
                try {
                    probe.start();
                } catch (RuntimeException e) {
                    log.warn("Falha ao iniciar sonda {}: {}", probe.getClass().getSimpleName(), e.toString());
                }
            }
        });
        schedule(0);
    }

    public synchronized void setInterval(int newIntervalMs) {
        if (newIntervalMs == intervalMs || closed) {
            return;
        }
        intervalMs = newIntervalMs;
        if (task != null) {
            task.cancel(false);
            schedule(newIntervalMs);
        }
        log.info("Intervalo de amostragem: {} ms", newIntervalMs);
    }

    public synchronized int intervalMs() {
        return intervalMs;
    }

    private void schedule(long initialDelayMs) {
        task = executor.scheduleAtFixedRate(this::tick, initialDelayMs, intervalMs, TimeUnit.MILLISECONDS);
    }

    /** One sampling pass; package-private for tests. */
    void tick() {
        if (closed) {
            return;
        }
        Snapshot.Builder builder = Snapshot.builder(clock.getAsLong());
        for (ResourceProbe probe : probes) {
            try {
                ResourceSample sample = probe.sample();
                builder.put(sample);
            } catch (RuntimeException e) {
                logRateLimited(probe, e);
            }
        }
        ticks++;
        try {
            publisher.publish(builder.build());
        } catch (RuntimeException e) {
            log.warn("Falha ao publicar amostra: {}", e.toString());
        }
    }

    private void logRateLimited(ResourceProbe probe, RuntimeException e) {
        // one warning per probe per minute; keeps a broken sensor from flooding the log
        Class<?> key = probe.getClass();
        long now = System.currentTimeMillis();
        Long last = lastErrorLog.get(key);
        if (last == null || now - last > 60_000) {
            lastErrorLog.put(key, now);
            log.warn("Sonda {} falhou: {}", probe.getClass().getSimpleName(), e.toString(), e);
        }
    }

    long ticks() {
        return ticks;
    }

    @Override
    public void close() {
        synchronized (this) {
            if (closed) {
                return;
            }
            closed = true;
            if (task != null) {
                task.cancel(false);
            }
        }
        executor.execute(() -> probes.forEach(p -> {
            try {
                p.close();
            } catch (RuntimeException e) {
                log.debug("Falha ao fechar sonda: {}", e.toString());
            }
        }));
        executor.shutdown();
        try {
            if (!executor.awaitTermination(3, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
