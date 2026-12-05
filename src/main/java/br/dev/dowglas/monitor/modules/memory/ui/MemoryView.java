package br.dev.dowglas.monitor.modules.memory.ui;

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
import br.dev.dowglas.monitor.core.ui.Theme;
import br.dev.dowglas.monitor.core.ui.chart.SegmentedBar;
import br.dev.dowglas.monitor.modules.memory.MemoryModule;
import br.dev.dowglas.monitor.modules.memory.domain.MemorySample;
import br.dev.dowglas.monitor.modules.memory.domain.MemoryStatic;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.util.List;

public final class MemoryView implements ResourceView {

    private static final double GB = 1024d * 1024 * 1024;
    private static final Color CACHED = Theme.MEMORY.deriveColor(0, 0.7, 0.55, 1);

    private final CardValue card = new CardValue("%");
    private final PanelHeader header = new PanelHeader(Icons.MEMORY, Theme.MEMORY);
    private final SegmentedBar bar = new SegmentedBar(10);
    private final Label used = value();
    private final Label cached = value();
    private final Label free = value();
    private final Label speed = value();
    private final Label slots = value();
    private final HBox slotBars = new HBox(3);
    private final Label form = value();
    private final Label reserved = value();
    private final VBox detail;
    private final ChartSpec chart = new ChartSpec(
            "Memória · uso",
            List.of(new ChartSpec.Line(MemoryModule.SERIES_USED, "Em uso", Theme.MEMORY, true)),
            100, "%",
            s -> s.limits().memory(),
            snap -> Formatters.integer(snap.percent(ResourceKind.MEMORY)),
            "%");
    private MemoryStatic shownInfo;

    public MemoryView() {
        VBox slotsBox = new VBox(4, slots, slotBars);
        HBox stats = new HBox(36,
                stat(dotLabel("Em uso", Theme.MEMORY), used),
                stat(dotLabel("Em cache", CACHED), cached),
                stat(dotLabel("Livre", Theme.LINE.brighter()), free),
                stat(plain("Velocidade"), speed),
                stat(plain("Slots usados"), slotsBox),
                stat(plain("Formato"), form),
                stat(plain("Reservado p/ hardware"), reserved));
        detail = new VBox(18, header, bar, stats);
        detail.getStyleClass().add("detail-body");
    }

    private static Label value() {
        Label l = new Label(Formatters.ABSENT);
        l.getStyleClass().add("stat-value");
        return l;
    }

    private static Node plain(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("stat-label");
        return l;
    }

    private static Node dotLabel(String text, Color color) {
        Label l = new Label(text);
        l.getStyleClass().add("stat-label");
        HBox box = new HBox(6, new Circle(4, color), l);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static VBox stat(Node label, Node value) {
        VBox box = new VBox(6, label, value);
        box.getStyleClass().add("stat");
        return box;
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

    private static double shownTotal(MemorySample s) {
        return Metric.isPresent(s.info().installedBytes()) ? s.info().installedBytes() : s.totalBytes();
    }

    @Override
    public void updateCard(Snapshot snapshot, AlertState alerts, Settings settings) {
        MemorySample s = snapshot.get(ResourceKind.MEMORY, MemorySample.class);
        if (s == null) {
            card.setValue(Formatters.ABSENT);
            return;
        }
        card.setValue(Formatters.integer(s.percent()));
        card.setCaption(Formatters.usedOfTotalGb(s.usedBytes(), shownTotal(s)));
        card.setAlert(alerts.isActive(AlertKind.MEMORY_USAGE));
    }

    @Override
    public void updateDetail(Snapshot snapshot, AlertState alerts, Settings settings) {
        MemorySample s = snapshot.get(ResourceKind.MEMORY, MemorySample.class);
        if (s == null) {
            return;
        }
        if (s.info() != shownInfo) {
            shownInfo = s.info();
            MemoryStatic info = s.info();
            header.setTitle((Formatters.integer(shownTotal(s) / GB) + " GB " + info.type()).strip());
            String sub = Metric.isPresent(info.speedMTs()) ? Formatters.integer(info.speedMTs()) + " MT/s" : "";
            if (info.slotsTotal() > 0) {
                sub += (sub.isEmpty() ? "" : " · ") + info.slotsUsed() + " de " + info.slotsTotal() + " slots ocupados";
            }
            header.setSubtitle(sub);
            speed.setText(Metric.isPresent(info.speedMTs()) ? Formatters.integer(info.speedMTs()) + " MT/s" : Formatters.ABSENT);
            slots.setText(info.slotsTotal() > 0 ? info.slotsUsed() + " de " + info.slotsTotal()
                    : info.slotsUsed() > 0 ? Integer.toString(info.slotsUsed()) : Formatters.ABSENT);
            form.setText(info.formFactor().isEmpty() ? Formatters.ABSENT : info.formFactor());
            rebuildSlotBars(info);
        }
        double total = s.totalBytes();
        double cachedBytes = Metric.orElse(s.cachedBytes(), 0);
        bar.setSegments(new double[] {s.usedBytes() / total, cachedBytes / total},
                new Color[] {Theme.MEMORY, CACHED});
        used.setText(Formatters.fixed(s.usedBytes() / GB, 1) + " GB");
        cached.setText(Metric.isPresent(s.cachedBytes()) ? Formatters.fixed(s.cachedBytes() / GB, 1) + " GB" : Formatters.ABSENT);
        free.setText(Formatters.fixed(s.freeBytes() / GB, 1) + " GB");
        double res = s.reservedBytes();
        reserved.setText(Metric.isPresent(res) ? Formatters.bytes(res).replace(",0 ", " ") : Formatters.ABSENT);
    }

    private void rebuildSlotBars(MemoryStatic info) {
        slotBars.getChildren().clear();
        int total = Math.max(info.slotsTotal(), info.slotsUsed());
        for (int i = 0; i < total; i++) {
            Region r = new Region();
            r.getStyleClass().add(i < info.slotsUsed() ? "slot-used" : "slot-free");
            slotBars.getChildren().add(r);
        }
    }
}
