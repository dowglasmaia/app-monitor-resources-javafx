package br.dev.dowglas.monitor.modules.cpu.ui;

import br.dev.dowglas.monitor.core.domain.AlertKind;
import br.dev.dowglas.monitor.core.domain.AlertState;
import br.dev.dowglas.monitor.core.domain.Metric;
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
import br.dev.dowglas.monitor.modules.cpu.CpuModule;
import br.dev.dowglas.monitor.modules.cpu.domain.CpuSample;
import br.dev.dowglas.monitor.modules.cpu.domain.CpuStatic;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

public final class CpuView implements ResourceView {

    private final CardValue card = new CardValue("%");
    private final PanelHeader header = new PanelHeader(Icons.CPU, Theme.CPU);
    private final Stat current = new Stat("Frequência atual");
    private final Stat base = new Stat("Frequência base");
    private final Stat l2 = new Stat("Cache L2");
    private final Stat l3 = new Stat("Cache L3");
    private final Stat temperature = new Stat("Temperatura");
    private final Label legend = new Label();
    private final CoreGrid grid = new CoreGrid();
    private final VBox detail;
    private final ChartSpec chart = new ChartSpec(
            "CPU · uso total",
            List.of(new ChartSpec.Line(CpuModule.SERIES_TOTAL, "Uso total", Theme.CPU, true)),
            100, "%",
            s -> s.limits().cpu(),
            snap -> Formatters.integer(snap.percent(ResourceKind.CPU)),
            "%");
    private CpuStatic shownInfo;

    public CpuView() {
        HBox stats = new HBox(36, current, base, l2, l3, temperature);
        Label threads = new Label("Threads lógicas");
        threads.getStyleClass().add("section-label");
        legend.getStyleClass().add("legend-note");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox threadsRow = new HBox(threads, spacer, legend);
        threadsRow.setAlignment(Pos.CENTER_LEFT);
        detail = new VBox(16, header, stats, threadsRow, grid);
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
        CpuSample s = snapshot.get(ResourceKind.CPU, CpuSample.class);
        if (s == null) {
            card.setValue(Formatters.ABSENT);
            card.setCaption("");
            return;
        }
        card.setValue(Formatters.integer(s.total()));
        String caption = Metric.isPresent(s.currentHz()) ? Formatters.ghz(s.currentHz()) + " GHz" : "";
        if (Metric.isPresent(s.temperatureC())) {
            caption = caption.isEmpty() ? Formatters.celsius(s.temperatureC()) : caption + " · " + Formatters.celsius(s.temperatureC());
        }
        card.setCaption(caption);
        card.setAlert(alerts.isActive(AlertKind.CPU_USAGE));
    }

    @Override
    public void updateDetail(Snapshot snapshot, AlertState alerts, Settings settings) {
        CpuSample s = snapshot.get(ResourceKind.CPU, CpuSample.class);
        if (s == null) {
            return;
        }
        if (s.info() != shownInfo) {
            shownInfo = s.info();
            header.setTitle(s.info().name());
            header.setSubtitle(s.info().physicalCores() + " núcleos · " + s.info().logicalThreads() + " threads lógicas");
            base.setValue(Formatters.ghz(s.info().baseHz()) + " GHz");
            l2.setValue(Formatters.bytes(s.info().l2Bytes()));
            l3.setValue(Formatters.bytes(s.info().l3Bytes()));
        }
        current.setValue(Metric.isPresent(s.currentHz()) ? Formatters.ghz(s.currentHz()) + " GHz" : Formatters.ABSENT);
        temperature.setValue(Formatters.celsius(s.temperatureC()));
        double limit = settings.limits().cpu();
        legend.setText("Amarelo: acima de " + Formatters.integer(limit) + "%");
        grid.update(s.threadLoads(), limit);
    }
}
