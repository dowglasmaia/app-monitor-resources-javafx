package br.dev.dowglas.monitor.modules.memory.domain;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.ResourceSample;

/** Memory split in "in use", "cached" and "free" (they add up to {@code totalBytes}). */
public record MemorySample(double totalBytes, double usedBytes, double cachedBytes, double freeBytes, MemoryStatic info)
        implements ResourceSample {

    /**
     * Builds a sample from what the OS reports.
     *
     * @param total     memory visible to the OS
     * @param available memory available to programs (cached + free)
     * @param cache     standby/system cache, or NaN when unknown
     */
    public static MemorySample of(double total, double available, double cache, MemoryStatic info) {
        double used = Math.max(0, total - available);
        double cached = Double.isNaN(cache) ? Metric.ABSENT : Math.max(0, Math.min(cache, available));
        double free = Double.isNaN(cached) ? available : available - cached;
        return new MemorySample(total, used, cached, free, info);
    }

    @Override
    public ResourceKind kind() {
        return ResourceKind.MEMORY;
    }

    @Override
    public double percent() {
        return Metric.percentOf(usedBytes, totalBytes);
    }

    /** Installed but not visible to the OS (firmware, integrated graphics). */
    public double reservedBytes() {
        if (Double.isNaN(info.installedBytes()) || info.installedBytes() < totalBytes) {
            return Metric.ABSENT;
        }
        return info.installedBytes() - totalBytes;
    }
}
