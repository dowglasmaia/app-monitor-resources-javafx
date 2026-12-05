package br.dev.dowglas.monitor.modules.jvm;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.module.HistorySeries;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceModule;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.core.module.ResourceView;
import br.dev.dowglas.monitor.core.module.ViewContext;
import br.dev.dowglas.monitor.modules.jvm.collector.JvmProbe;
import br.dev.dowglas.monitor.modules.jvm.ui.JvmStrip;

import java.util.List;

/** The Monitor's own JVM, shown in the footer (always real, also in demo mode). */
public final class JvmModule implements ResourceModule {

    @Override
    public ResourceKind kind() {
        return ResourceKind.JVM;
    }

    @Override
    public boolean showsCard() {
        return false;
    }

    @Override
    public ResourceProbe createProbe(ProbeContext context) {
        return new JvmProbe();
    }

    @Override
    public List<HistorySeries> historySeries() {
        return List.of();
    }

    @Override
    public ResourceView createView(ViewContext context) {
        return new JvmStrip();
    }
}
