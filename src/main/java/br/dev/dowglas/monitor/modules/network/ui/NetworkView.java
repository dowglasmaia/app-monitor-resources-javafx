package br.dev.dowglas.monitor.modules.network.ui;

import br.dev.dowglas.monitor.core.domain.AlertState;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.Snapshot;
import br.dev.dowglas.monitor.core.module.ChartSpec;
import br.dev.dowglas.monitor.core.module.ResourceView;
import br.dev.dowglas.monitor.core.settings.Settings;
import br.dev.dowglas.monitor.core.ui.CardValue;
import br.dev.dowglas.monitor.core.ui.Formatters;
import br.dev.dowglas.monitor.core.ui.Icons;
import br.dev.dowglas.monitor.core.ui.PanelHeader;
import br.dev.dowglas.monitor.core.ui.Stat;
import br.dev.dowglas.monitor.core.ui.Theme;
import br.dev.dowglas.monitor.modules.network.NetworkModule;
import br.dev.dowglas.monitor.modules.network.domain.NetworkSample;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

public final class NetworkView implements ResourceView {

    private final CardValue card = new CardValue("Mb/s ↓");
    private final PanelHeader header = new PanelHeader(Icons.NETWORK, Theme.NETWORK);
    private final Stat down = new Stat("Download");
    private final Stat up = new Stat("Upload");
    private final Stat latency = new Stat("Latência");
    private final VBox detail;
    private final ChartSpec chart = new ChartSpec(
            "Rede · vazão",
            List.of(new ChartSpec.Line(NetworkModule.SERIES_DOWN, "Download", Theme.NETWORK, true),
                    new ChartSpec.Line(NetworkModule.SERIES_UP, "Upload", Theme.SECONDARY_SERIES, false)),
            Double.NaN, "Mb/s",
            null,
            snap -> {
                NetworkSample s = snap.get(ResourceKind.NETWORK, NetworkSample.class);
                return s == null ? Formatters.ABSENT : Formatters.megabitsPerSecond(s.downBytesPerSec());
            },
            "Mb/s download");

    public NetworkView() {
        detail = new VBox(18, header, new HBox(36, down, up, latency));
        detail.getStyleClass().add("detail-body");
    }

    @Override
    public Node cardContent() {
        return card;
    }

    @Override
    public Node detail() {
        return detail;
    }

    @Override
    public ChartSpec chart() {
        return chart;
    }

    @Override
    public void updateCard(Snapshot snapshot, AlertState alerts, Settings settings) {
        NetworkSample s = snapshot.get(ResourceKind.NETWORK, NetworkSample.class);
        if (s == null) {
            card.setValue(Formatters.ABSENT);
            return;
        }
        card.setValue(Formatters.megabitsPerSecond(s.downBytesPerSec()));
        String caption = "↑ " + Formatters.megabitsPerSecond(s.upBytesPerSec()) + " Mb/s";
        if (!Double.isNaN(s.latencyMs())) {
            caption += " · " + Formatters.millis(s.latencyMs());
        }
        card.setCaption(caption);
    }

    @Override
    public void updateDetail(Snapshot snapshot, AlertState alerts, Settings settings) {
        NetworkSample s = snapshot.get(ResourceKind.NETWORK, NetworkSample.class);
        if (s == null) {
            return;
        }
        header.setTitle(s.interfaceName().isEmpty() ? "Sem conexão ativa" : s.interfaceName());
        header.setSubtitle(NetworkSample.linkLabel(s.linkBitsPerSec()));
        down.setValue(Formatters.megabitsPerSecond(s.downBytesPerSec()) + " Mb/s");
        up.setValue(Formatters.megabitsPerSecond(s.upBytesPerSec()) + " Mb/s");
        latency.setValue(Formatters.millis(s.latencyMs()));
    }
}
