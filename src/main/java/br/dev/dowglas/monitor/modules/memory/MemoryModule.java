package br.dev.dowglas.monitor.modules.memory;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.module.HistorySeries;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceModule;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.core.module.ResourceView;
import br.dev.dowglas.monitor.core.module.ViewContext;
import br.dev.dowglas.monitor.modules.memory.collector.MockMemoryProbe;
import br.dev.dowglas.monitor.modules.memory.collector.OshiMemoryProbe;
import br.dev.dowglas.monitor.modules.memory.ui.MemoryView;

import java.util.List;

/** Memory: in use / cached / free, modules, speed and slots. */
public final class MemoryModule implements ResourceModule {

    public static final String SERIES_USED = "memory.used";

    @Override
    public ResourceKind kind() {
        return ResourceKind.MEMORY;
    }

    @Override
    public ResourceProbe createProbe(ProbeContext context) {
        return context.mock() ? new MockMemoryProbe() : new OshiMemoryProbe(context);
    }

    @Override
    public List<HistorySeries> historySeries() {
        return List.of(new HistorySeries(SERIES_USED, s -> s.percent(ResourceKind.MEMORY)));
    }

    @Override
    public ResourceView createView(ViewContext context) {
        return new MemoryView();
    }
}
