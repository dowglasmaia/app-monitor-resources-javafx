package br.dev.dowglas.monitor.modules.cpu;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.module.HistorySeries;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceModule;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.core.module.ResourceView;
import br.dev.dowglas.monitor.core.module.ViewContext;
import br.dev.dowglas.monitor.modules.cpu.collector.MockCpuProbe;
import br.dev.dowglas.monitor.modules.cpu.collector.OshiCpuProbe;
import br.dev.dowglas.monitor.modules.cpu.ui.CpuView;

import java.util.List;

/** CPU: total and per-thread usage, clock, caches, temperature. */
public final class CpuModule implements ResourceModule {

    public static final String SERIES_TOTAL = "cpu.total";

    @Override
    public ResourceKind kind() {
        return ResourceKind.CPU;
    }

    @Override
    public ResourceProbe createProbe(ProbeContext context) {
        return context.mock() ? new MockCpuProbe() : new OshiCpuProbe(context);
    }

    @Override
    public List<HistorySeries> historySeries() {
        return List.of(new HistorySeries(SERIES_TOTAL, s -> s.percent(ResourceKind.CPU)));
    }

    @Override
    public ResourceView createView(ViewContext context) {
        return new CpuView();
    }
}
