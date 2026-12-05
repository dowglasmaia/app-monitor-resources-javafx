package br.dev.dowglas.monitor.modules.fps;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.module.HistorySeries;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceModule;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.core.module.ResourceView;
import br.dev.dowglas.monitor.core.module.ViewContext;
import br.dev.dowglas.monitor.modules.fps.collector.MockFpsProbe;
import br.dev.dowglas.monitor.modules.fps.collector.PresentMonFpsProbe;
import br.dev.dowglas.monitor.modules.fps.domain.FpsSample;
import br.dev.dowglas.monitor.modules.fps.ui.FpsView;

import java.util.List;

/** Game frame rate (PresentMon): FPS, average, 1% low, frametime. */
public final class FpsModule implements ResourceModule {

    public static final String SERIES_FPS = "fps.now";

    @Override
    public ResourceKind kind() {
        return ResourceKind.FPS;
    }

    @Override
    public ResourceProbe createProbe(ProbeContext context) {
        return context.mock() ? new MockFpsProbe() : new PresentMonFpsProbe(context);
    }

    @Override
    public List<HistorySeries> historySeries() {
        return List.of(new HistorySeries(SERIES_FPS, s -> {
            FpsSample f = s.get(ResourceKind.FPS, FpsSample.class);
            return f == null || !f.active() ? Metric.ABSENT : f.fpsNow();
        }));
    }

    @Override
    public ResourceView createView(ViewContext context) {
        return new FpsView();
    }
}
