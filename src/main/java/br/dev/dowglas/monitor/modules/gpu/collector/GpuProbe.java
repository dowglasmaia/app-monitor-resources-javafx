package br.dev.dowglas.monitor.modules.gpu.collector;

import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuSample;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuStatic;
import oshi.hardware.GraphicsCard;

import java.util.List;

/** GPU probe: static info from OSHI, live values from the provider chain. */
public final class GpuProbe implements ResourceProbe {

    private final ProbeContext context;
    private GpuStatic info = GpuStatic.UNKNOWN;
    private CompositeGpuProvider providers;

    public GpuProbe(ProbeContext context) {
        this.context = context;
    }

    @Override
    public void start() {
        info = readStatic(context.system().hardware().getGraphicsCards());
        providers = new CompositeGpuProvider(List.of(
                new LhmGpuProvider(context.lhm(), info.name()),
                new NvidiaSmiGpuProvider(),
                new WindowsCounterGpuProvider()));
        providers.start();
    }

    /** The card with the most VRAM (the discrete one on hybrid systems). */
    static GpuStatic readStatic(List<GraphicsCard> cards) {
        GraphicsCard best = null;
        for (GraphicsCard c : cards) {
            if (best == null || c.getVRam() > best.getVRam()) {
                best = c;
            }
        }
        if (best == null) {
            return GpuStatic.UNKNOWN;
        }
        return new GpuStatic(best.getName(), best.getVRam() > 0 ? best.getVRam() : Double.NaN,
                GpuStatic.cleanDriver(best.getVersionInfo()));
    }

    @Override
    public ResourceSample sample() {
        return new GpuSample(providers.read(), info, providers.name());
    }

    @Override
    public void close() {
        if (providers != null) {
            providers.close();
        }
    }
}
