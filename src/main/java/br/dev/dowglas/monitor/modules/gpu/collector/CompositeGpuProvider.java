package br.dev.dowglas.monitor.modules.gpu.collector;

import br.dev.dowglas.monitor.modules.gpu.domain.GpuReading;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.function.LongSupplier;

/**
 * Chains GPU sources by priority. Only the first one starts; the next is started lazily when all
 * started sources are dead or none delivered data within {@link #GRACE_MS}. Fields are merged:
 * a higher-priority source wins, lower ones fill what it lacks (e.g. VRAM from counters).
 */
public final class CompositeGpuProvider implements GpuProvider {

    static final long GRACE_MS = 10_000;
    private static final Logger log = LoggerFactory.getLogger(CompositeGpuProvider.class);

    private final List<GpuProvider> providers;
    private final LongSupplier clockMs;
    private int started;
    private long lastStartMs;
    private long lastDataMs;
    private String source = "";

    public CompositeGpuProvider(List<GpuProvider> providers) {
        this(providers, System::currentTimeMillis);
    }

    CompositeGpuProvider(List<GpuProvider> providers, LongSupplier clockMs) {
        this.providers = List.copyOf(providers);
        this.clockMs = clockMs;
    }

    @Override
    public String name() {
        return source;
    }

    @Override
    public void start() {
        startNext();
    }

    private void startNext() {
        if (started >= providers.size()) {
            return;
        }
        GpuProvider p = providers.get(started++);
        log.info("Fonte de GPU: {}", p.name());
        p.start();
        lastStartMs = clockMs.getAsLong();
    }

    @Override
    public GpuReading read() {
        GpuReading merged = GpuReading.EMPTY;
        String first = "";
        boolean allDead = true;
        for (int i = 0; i < started; i++) {
            GpuProvider p = providers.get(i);
            GpuReading r = p.read();
            if (r.hasAny()) {
                merged = merged.orElse(r);
                if (first.isEmpty()) {
                    first = p.name();
                }
            }
            allDead &= p.isDead();
        }
        long now = clockMs.getAsLong();
        if (merged.hasAny()) {
            lastDataMs = now;
            source = first;
        }
        boolean stale = now - Math.max(lastDataMs, lastStartMs) > GRACE_MS;
        if (started < providers.size() && (allDead || stale)) {
            startNext();
        }
        return merged;
    }

    public int startedCount() {
        return started;
    }

    @Override
    public boolean isDead() {
        for (int i = 0; i < started; i++) {
            if (!providers.get(i).isDead()) {
                return false;
            }
        }
        return started >= providers.size();
    }

    @Override
    public void close() {
        for (int i = 0; i < started; i++) {
            providers.get(i).close();
        }
    }
}
