package br.dev.dowglas.monitor.modules.jvm.collector;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.modules.jvm.domain.JvmSample;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.OperatingSystemMXBean;
import java.lang.management.ThreadMXBean;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Reads the Monitor's own JVM through the platform MXBeans. Refreshes at most every 2 s and
 * returns the cached sample in between (the footer does not need more).
 */
public final class JvmProbe implements ResourceProbe {

    private static final long REFRESH_NANOS = 2_000_000_000L;

    private final MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
    private final ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    private final List<GarbageCollectorMXBean> collectors = ManagementFactory.getGarbageCollectorMXBeans();
    private final OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
    private final String collectorNames = collectors.stream().map(GarbageCollectorMXBean::getName)
            .collect(Collectors.joining(", "));
    private final int cores = Math.max(1, Runtime.getRuntime().availableProcessors());
    private JvmSample cached;
    private long cachedAt;
    private long lastCpuNanos = -1;
    private long lastWallNanos;

    @Override
    public ResourceSample sample() {
        long now = System.nanoTime();
        if (cached != null && now - cachedAt < REFRESH_NANOS) {
            return cached;
        }
        MemoryUsage heap = memory.getHeapMemoryUsage();
        long count = 0;
        long millis = 0;
        for (GarbageCollectorMXBean gc : collectors) {
            count += Math.max(0, gc.getCollectionCount());
            millis += Math.max(0, gc.getCollectionTime());
        }
        cached = new JvmSample(heap.getUsed(), heap.getCommitted(), heap.getMax() > 0 ? heap.getMax() : Metric.ABSENT,
                count, millis, threads.getThreadCount(), processCpu(now), collectorNames);
        cachedAt = now;
        return cached;
    }

    /**
     * Share of the whole machine used by this process since the previous refresh, from the
     * process CPU time (GetProcessTimes on Windows). {@code getProcessCpuLoad()} is avoided: on
     * Windows it goes through PDH and showed up as the sampler thread's main cost in JFR.
     */
    private double processCpu(long now) {
        if (!(os instanceof com.sun.management.OperatingSystemMXBean sunOs)) {
            return Metric.ABSENT;
        }
        long cpuNanos = sunOs.getProcessCpuTime();
        double result = Metric.ABSENT;
        if (cpuNanos >= 0 && lastCpuNanos >= 0 && now > lastWallNanos) {
            result = Math.max(0, 100.0 * (cpuNanos - lastCpuNanos) / (now - lastWallNanos) / cores);
        }
        lastCpuNanos = cpuNanos;
        lastWallNanos = now;
        return result;
    }
}
