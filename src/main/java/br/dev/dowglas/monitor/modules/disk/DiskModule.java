package br.dev.dowglas.monitor.modules.disk;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.module.HistorySeries;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceModule;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.core.module.ResourceView;
import br.dev.dowglas.monitor.core.module.ViewContext;
import br.dev.dowglas.monitor.modules.disk.collector.MockDiskProbe;
import br.dev.dowglas.monitor.modules.disk.collector.OshiDiskProbe;
import br.dev.dowglas.monitor.modules.disk.ui.DiskView;

import java.util.List;

/** Disk: active time, read/write rates and volume usage. */
public final class DiskModule implements ResourceModule {

    public static final String SERIES_ACTIVE = "disk.active";

    @Override
    public ResourceKind kind() {
        return ResourceKind.DISK;
    }

    @Override
    public ResourceProbe createProbe(ProbeContext context) {
        return context.mock() ? new MockDiskProbe() : new OshiDiskProbe(context);
    }

    @Override
    public List<HistorySeries> historySeries() {
        return List.of(new HistorySeries(SERIES_ACTIVE, s -> s.percent(ResourceKind.DISK)));
    }

    @Override
    public ResourceView createView(ViewContext context) {
        return new DiskView();
    }
}
