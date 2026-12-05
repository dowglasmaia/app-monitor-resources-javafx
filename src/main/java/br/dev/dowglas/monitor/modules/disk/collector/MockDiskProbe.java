package br.dev.dowglas.monitor.modules.disk.collector;

import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.modules.disk.domain.DiskSample;
import br.dev.dowglas.monitor.modules.disk.domain.VolumeInfo;

import java.util.List;
import java.util.Random;

/** Three volumes and light activity (template values). */
public final class MockDiskProbe implements ResourceProbe {

    private static final double GB = 1e9;
    private static final double MB = 1024d * 1024;
    private static final List<VolumeInfo> VOLUMES = List.of(
            new VolumeInfo("C:", "Sistema", "Samsung SSD 980 PRO", 310 * GB, 500 * GB),
            new VolumeInfo("D:", "Jogos", "Crucial MX500", 860 * GB, 1000 * GB),
            new VolumeInfo("E:", "Arquivos", "Seagate Barracuda", 1.6e12, 4e12));

    private final Random random = new Random(7);

    @Override
    public ResourceSample sample() {
        double active = Math.max(0, 12 + random.nextGaussian() * 3);
        return new DiskSample(active, (84 + random.nextGaussian() * 6) * MB, (12 + random.nextGaussian() * 2) * MB, VOLUMES);
    }
}
