package br.dev.dowglas.monitor.modules.disk.collector;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.modules.disk.domain.DiskRates;
import br.dev.dowglas.monitor.modules.disk.domain.DiskSample;
import br.dev.dowglas.monitor.modules.disk.domain.VolumeInfo;
import oshi.hardware.HWDiskStore;
import oshi.hardware.HWPartition;
import oshi.software.os.OSFileStore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Disk activity from OSHI physical disk counters; volumes (space, model) refreshed every 30 s.
 * On Windows only volumes backed by a physical partition are listed (virtual drives such as
 * cloud-sync mounts are skipped).
 */
public final class OshiDiskProbe implements ResourceProbe {

    private static final long VOLUME_REFRESH_MS = 30_000;

    private final ProbeContext context;
    private List<HWDiskStore> disks = List.of();
    private long[] prevRead;
    private long[] prevWrite;
    private long[] prevBusy;
    private long prevNanos;
    private List<VolumeInfo> volumes = List.of();
    private long volumesAt;

    public OshiDiskProbe(ProbeContext context) {
        this.context = context;
    }

    @Override
    public void start() {
        disks = context.system().hardware().getDiskStores();
        int n = disks.size();
        prevRead = new long[n];
        prevWrite = new long[n];
        prevBusy = new long[n];
        for (int i = 0; i < n; i++) {
            HWDiskStore d = disks.get(i);
            prevRead[i] = d.getReadBytes();
            prevWrite[i] = d.getWriteBytes();
            prevBusy[i] = d.getTransferTime();
        }
        prevNanos = System.nanoTime();
        refreshVolumes();
    }

    @Override
    public ResourceSample sample() {
        long now = System.nanoTime();
        double elapsedMs = (now - prevNanos) / 1e6;
        prevNanos = now;
        double active = Metric.ABSENT;
        double read = 0;
        double write = 0;
        for (int i = 0; i < disks.size(); i++) {
            HWDiskStore d = disks.get(i);
            d.updateAttributes();
            long r = d.getReadBytes();
            long w = d.getWriteBytes();
            long busy = d.getTransferTime();
            read += Metric.orElse(DiskRates.perSecond(prevRead[i], r, elapsedMs), 0);
            write += Metric.orElse(DiskRates.perSecond(prevWrite[i], w, elapsedMs), 0);
            double a = DiskRates.activePercent(prevBusy[i], busy, elapsedMs);
            if (Metric.isPresent(a) && (Double.isNaN(active) || a > active)) {
                active = a;
            }
            prevRead[i] = r;
            prevWrite[i] = w;
            prevBusy[i] = busy;
        }
        if (System.currentTimeMillis() - volumesAt > VOLUME_REFRESH_MS) {
            refreshVolumes();
        }
        return new DiskSample(active, read, write, volumes);
    }

    private void refreshVolumes() {
        volumesAt = System.currentTimeMillis();
        Map<String, String> modelByMount = new HashMap<>();
        for (HWDiskStore d : disks) {
            for (HWPartition p : d.getPartitions()) {
                if (p.getMountPoint() != null && !p.getMountPoint().isBlank()) {
                    modelByMount.put(normalize(p.getMountPoint()), DiskRates.cleanModel(d.getModel()));
                }
            }
        }
        List<VolumeInfo> list = new ArrayList<>();
        for (OSFileStore fs : context.system().operatingSystem().getFileSystem().getFileStores(true)) {
            if (fs.getTotalSpace() <= 0) {
                continue;
            }
            String mount = normalize(fs.getMount());
            String model = modelByMount.get(mount);
            if (model == null && !modelByMount.isEmpty()) {
                continue;
            }
            String label = fs.getLabel();
            if ((label == null || label.isBlank()) && mount.equalsIgnoreCase(String.valueOf(System.getenv("SystemDrive")))) {
                label = "Sistema";
            }
            list.add(new VolumeInfo(mount, label, model == null ? "" : model,
                    fs.getTotalSpace() - fs.getUsableSpace(), fs.getTotalSpace()));
        }
        volumes = List.copyOf(list);
    }

    /** "C:\\" → "C:"; Unix mounts unchanged. */
    static String normalize(String mount) {
        String m = mount.strip();
        if (m.length() >= 2 && m.charAt(1) == ':') {
            return m.substring(0, 2).toUpperCase(Locale.ROOT);
        }
        return m;
    }
}
