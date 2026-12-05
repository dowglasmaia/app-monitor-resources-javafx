package br.dev.dowglas.monitor.modules.disk.ui;

import br.dev.dowglas.monitor.core.domain.AlertKind;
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
import br.dev.dowglas.monitor.core.ui.chart.UsageBar;
import br.dev.dowglas.monitor.modules.disk.DiskModule;
import br.dev.dowglas.monitor.modules.disk.domain.DiskSample;
import br.dev.dowglas.monitor.modules.disk.domain.VolumeInfo;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

public final class DiskView implements ResourceView {

    private static final int COLUMNS = 3;

    private final CardValue card = new CardValue("%");
    private final PanelHeader header = new PanelHeader(Icons.DISK, Theme.DISK);
    private final Stat active = new Stat("Tempo ativo");
    private final Stat read = new Stat("Leitura");
    private final Stat write = new Stat("Gravação");
    private final GridPane volumesGrid = new GridPane();
    private final VBox detail;
    private final ChartSpec chart = new ChartSpec(
            "Disco · tempo ativo",
            List.of(new ChartSpec.Line(DiskModule.SERIES_ACTIVE, "Tempo ativo", Theme.DISK, true)),
            100, "%",
            s -> s.limits().diskActive(),
            snap -> Formatters.integer(snap.percent(ResourceKind.DISK)),
            "%");
    private List<VolumeInfo> shownVolumes = List.of();
    private VolumeRow[] rows = new VolumeRow[0];

    public DiskView() {
        volumesGrid.setHgap(28);
        volumesGrid.setVgap(14);
        for (int i = 0; i < COLUMNS; i++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(100.0 / COLUMNS);
            volumesGrid.getColumnConstraints().add(c);
        }
        HBox stats = new HBox(36, active, read, write);
        header.setSubtitle("Atividade de todos os discos");
        detail = new VBox(18, header, stats, volumesGrid);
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
        DiskSample s = snapshot.get(ResourceKind.DISK, DiskSample.class);
        if (s == null) {
            card.setValue(Formatters.ABSENT);
            return;
        }
        card.setValue(Formatters.integer(s.activePercent()));
        card.setCaption("L " + Formatters.megabytesPerSecond(s.readBytesPerSec())
                + " · G " + Formatters.megabytesPerSecond(s.writeBytesPerSec()) + " MB/s");
        card.setAlert(alerts.isActive(AlertKind.DISK_ACTIVE));
    }

    @Override
    public void updateDetail(Snapshot snapshot, AlertState alerts, Settings settings) {
        DiskSample s = snapshot.get(ResourceKind.DISK, DiskSample.class);
        if (s == null) {
            return;
        }
        active.setValue(Formatters.integer(s.activePercent()) + "%");
        active.setAlert(alerts.isActive(AlertKind.DISK_ACTIVE));
        read.setValue(Formatters.megabytesPerSecond(s.readBytesPerSec()) + " MB/s");
        write.setValue(Formatters.megabytesPerSecond(s.writeBytesPerSec()) + " MB/s");
        if (!s.volumes().equals(shownVolumes)) {
            boolean sameMounts = s.volumes().size() == shownVolumes.size();
            for (int i = 0; sameMounts && i < s.volumes().size(); i++) {
                sameMounts = s.volumes().get(i).mount().equals(shownVolumes.get(i).mount());
            }
            if (!sameMounts) {
                rebuild(s.volumes().size());
            }
            shownVolumes = s.volumes();
            for (int i = 0; i < rows.length; i++) {
                rows[i].set(shownVolumes.get(i));
            }
            int n = shownVolumes.size();
            header.setTitle(n == 1 ? "1 volume" : n + " volumes");
        }
    }

    private void rebuild(int count) {
        volumesGrid.getChildren().clear();
        rows = new VolumeRow[count];
        for (int i = 0; i < count; i++) {
            rows[i] = new VolumeRow();
            volumesGrid.add(rows[i], i % COLUMNS, i / COLUMNS);
        }
    }

    private static final class VolumeRow extends VBox {
        private final Label title = new Label();
        private final Label space = new Label();
        private final Label model = new Label();
        private final UsageBar bar = new UsageBar(Theme.DISK, 6);

        VolumeRow() {
            title.getStyleClass().add("volume-title");
            space.getStyleClass().add("volume-space");
            model.getStyleClass().add("volume-model");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox top = new HBox(title, spacer, space);
            top.setAlignment(Pos.CENTER_LEFT);
            getChildren().addAll(top, model, bar);
            setSpacing(5);
        }

        void set(VolumeInfo v) {
            title.setText(v.title());
            space.setText(Formatters.usedOfTotal(v.usedBytes(), v.totalBytes()));
            model.setText(v.model().isEmpty() ? " " : v.model());
            bar.set(v.usedPercent(), Theme.DISK);
        }
    }
}
