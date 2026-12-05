package br.dev.dowglas.monitor.modules.gpu;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.module.HistorySeries;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceModule;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.core.module.ResourceView;
import br.dev.dowglas.monitor.core.module.ViewContext;
import br.dev.dowglas.monitor.modules.gpu.collector.GpuProbe;
import br.dev.dowglas.monitor.modules.gpu.collector.MockGpuProbe;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuSample;
import br.dev.dowglas.monitor.modules.gpu.ui.GpuView;

import java.util.List;

/** GPU: usage, VRAM, temperature and power. */
public final class GpuModule implements ResourceModule {

    public static final String SERIES_USAGE = "gpu.usage";
    public static final String SERIES_VRAM = "gpu.vram";

    @Override
    public ResourceKind kind() {
        return ResourceKind.GPU;
    }

    @Override
    public ResourceProbe createProbe(ProbeContext context) {
        return context.mock() ? new MockGpuProbe() : new GpuProbe(context);
    }

    @Override
    public List<HistorySeries> historySeries() {
        return List.of(
                new HistorySeries(SERIES_USAGE, s -> s.percent(ResourceKind.GPU)),
                new HistorySeries(SERIES_VRAM, s -> {
                    GpuSample g = s.get(ResourceKind.GPU, GpuSample.class);
                    return g == null ? Metric.ABSENT : g.vramPercent();
                }));
    }

    @Override
    public ResourceView createView(ViewContext context) {
        return new GpuView();
    }
}
