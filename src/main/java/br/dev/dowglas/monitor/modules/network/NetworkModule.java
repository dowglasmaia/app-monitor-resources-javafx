package br.dev.dowglas.monitor.modules.network;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.module.HistorySeries;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceModule;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.core.module.ResourceView;
import br.dev.dowglas.monitor.core.module.ViewContext;
import br.dev.dowglas.monitor.modules.network.collector.MockNetworkProbe;
import br.dev.dowglas.monitor.modules.network.collector.OshiNetworkProbe;
import br.dev.dowglas.monitor.modules.network.domain.NetworkSample;
import br.dev.dowglas.monitor.modules.network.ui.NetworkView;

import java.util.List;

/** Network: download/upload of the active interface and gateway latency. History in Mb/s. */
public final class NetworkModule implements ResourceModule {

    public static final String SERIES_DOWN = "network.down";
    public static final String SERIES_UP = "network.up";

    @Override
    public ResourceKind kind() {
        return ResourceKind.NETWORK;
    }

    @Override
    public ResourceProbe createProbe(ProbeContext context) {
        return context.mock() ? new MockNetworkProbe() : new OshiNetworkProbe(context);
    }

    @Override
    public List<HistorySeries> historySeries() {
        return List.of(
                new HistorySeries(SERIES_DOWN, s -> {
                    NetworkSample n = s.get(ResourceKind.NETWORK, NetworkSample.class);
                    return n == null ? Metric.ABSENT : NetworkSample.toMegabits(n.downBytesPerSec());
                }),
                new HistorySeries(SERIES_UP, s -> {
                    NetworkSample n = s.get(ResourceKind.NETWORK, NetworkSample.class);
                    return n == null ? Metric.ABSENT : NetworkSample.toMegabits(n.upBytesPerSec());
                }));
    }

    @Override
    public ResourceView createView(ViewContext context) {
        return new NetworkView();
    }
}
