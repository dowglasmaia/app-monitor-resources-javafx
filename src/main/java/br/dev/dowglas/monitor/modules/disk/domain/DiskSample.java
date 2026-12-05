package br.dev.dowglas.monitor.modules.disk.domain;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.ResourceSample;

import java.util.List;

/**
 * Disk activity: {@code activePercent} is the busiest physical disk's active time (what the
 * alert watches); read/write rates are summed over all disks.
 */
public record DiskSample(double activePercent, double readBytesPerSec, double writeBytesPerSec, List<VolumeInfo> volumes)
        implements ResourceSample {

    public DiskSample {
        volumes = List.copyOf(volumes);
    }

    @Override
    public ResourceKind kind() {
        return ResourceKind.DISK;
    }

    @Override
    public double percent() {
        return activePercent;
    }
}
