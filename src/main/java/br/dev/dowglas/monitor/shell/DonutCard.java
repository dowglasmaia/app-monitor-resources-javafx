package br.dev.dowglas.monitor.shell;

import br.dev.dowglas.monitor.core.domain.AlertKind;
import br.dev.dowglas.monitor.core.domain.AlertState;
import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.Snapshot;
import br.dev.dowglas.monitor.core.settings.Settings;
import br.dev.dowglas.monitor.core.ui.Formatters;
import br.dev.dowglas.monitor.core.ui.Icons;
import br.dev.dowglas.monitor.core.ui.Theme;
import br.dev.dowglas.monitor.core.ui.chart.CanvasRegion;
import br.dev.dowglas.monitor.core.ui.chart.DonutRingChart;
import javafx.geometry.Pos;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** "Uso dos recursos": four-segment ring, alert summary in the center, callout pill and legend. */
final class DonutCard extends VBox {

    private static final double RING_SIZE = 250;

    private final DashboardViewModel vm;
    private final DonutRingChart ring = new DonutRingChart();
    private final Label chip = new Label();
    private final Label big = new Label();
    private final Label sub = new Label();
    private final Hyperlink details = new Hyperlink("Ver detalhes");
    private final Label pillText = new Label();
    private final Label pillBadge = new Label();
    private final HBox pill = new HBox(8, pillText, pillBadge);
    private final Map<ResourceKind, Label> legendValues = new EnumMap<>(ResourceKind.class);
    private final Set<ResourceKind> alerted = EnumSet.noneOf(ResourceKind.class);
    private ResourceKind pillKind;

    DonutCard(DashboardViewModel vm) {
        this.vm = vm;
        getStyleClass().add("panel");

        Label title = new Label("Uso dos recursos");
        title.getStyleClass().add("panel-head");
        HBox head = new HBox(10, Icons.tile(Icons.GAUGE, Theme.CPU), title);
        head.setAlignment(Pos.CENTER_LEFT);

        chip.getStyleClass().add("donut-chip");
        big.getStyleClass().add("donut-big");
        sub.getStyleClass().add("donut-sub");
        details.getStyleClass().add("donut-link");
        details.setFocusTraversable(false);
        details.setOnAction(e -> vm.selectPrimaryAlert());
        VBox center = new VBox(4, chip, big, sub, details);
        center.setAlignment(Pos.CENTER);
        center.setMaxSize(150, 150);
        center.setPickOnBounds(false);

        pill.getStyleClass().add("donut-pill");
        pill.setAlignment(Pos.CENTER_LEFT);
        pillText.getStyleClass().add("donut-pill-text");
        pillBadge.getStyleClass().add("donut-pill-badge");
        pill.setVisible(false);
        pill.setMouseTransparent(true);

        CalloutLayer callouts = new CalloutLayer();
        StackPane donut = new StackPane(ring, center, callouts);
        donut.setMinSize(RING_SIZE, RING_SIZE);
        donut.setPrefSize(RING_SIZE, RING_SIZE);
        donut.setMaxSize(RING_SIZE, RING_SIZE);

        VBox legend = new VBox(14);
        legend.setAlignment(Pos.CENTER_LEFT);
        for (ResourceKind kind : DonutRingChart.ORDER) {
            Label name = new Label(kind.label());
            name.getStyleClass().add("legend-label");
            Label value = new Label(Formatters.ABSENT);
            value.getStyleClass().add("legend-value");
            legendValues.put(kind, value);
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox row = new HBox(8, new Circle(4, Theme.color(kind)), name, spacer, value);
            row.setAlignment(Pos.CENTER_LEFT);
            legend.getChildren().add(row);
        }
        HBox.setHgrow(legend, Priority.ALWAYS);

        HBox body = new HBox(22, donut, legend);
        body.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(body, Priority.ALWAYS);
        getChildren().addAll(head, body);
        setSpacing(8);
        showSummary(AlertState.NONE, 0);
    }

    CanvasRegion canvas() {
        return ring;
    }

    void update(Snapshot snap, AlertState alerts, Settings settings) {
        alerted.clear();
        int present = 0;
        for (ResourceKind kind : DonutRingChart.ORDER) {
            double p = snap.percent(kind);
            if (Metric.isPresent(p)) {
                present++;
            }
            boolean alert = alerts.isAlert(kind);
            if (alert) {
                alerted.add(kind);
            }
            Label value = legendValues.get(kind);
            value.setText(Metric.isPresent(p) ? Formatters.integer(p) + "%" : Formatters.ABSENT);
            value.setTextFill(alert ? Theme.ALERT : Theme.TEXT);
        }
        ring.setValues(snap.percent(ResourceKind.CPU), snap.percent(ResourceKind.MEMORY),
                snap.percent(ResourceKind.DISK), snap.percent(ResourceKind.GPU), alerted);
        showSummary(alerts, present);
        showPill(snap, alerts, settings);
    }

    private void showSummary(AlertState alerts, int present) {
        chip.setText(present + (present == 1 ? " recurso" : " recursos"));
        if (alerts.isEmpty()) {
            big.setText("Tudo ok");
            big.setTextFill(Theme.TEXT);
            sub.setText("Nenhum limite excedido");
            details.setVisible(false);
        } else {
            big.setText(alerts.count() + (alerts.count() == 1 ? " alerta" : " alertas"));
            big.setTextFill(Theme.ALERT);
            sub.setText(alerts.headline());
            details.setVisible(true);
        }
    }

    private void showPill(Snapshot snap, AlertState alerts, Settings settings) {
        AlertKind primary = null;
        for (AlertKind kind : alerts.active()) {
            if (DonutRingChart.ORDER.contains(kind.resource())) {
                primary = kind;
                break;
            }
        }
        if (primary == null) {
            pill.setVisible(false);
            pillKind = null;
            return;
        }
        double value = primary.read(snap);
        double limit = settings.limits().limitFor(primary);
        String unit = primary.isTemperature() ? " °C" : "%";
        pillText.setText(primary.resource().label() + " " + Formatters.integer(value) + unit);
        pillText.setTextFill(Theme.ALERT);
        pillBadge.setText("acima de " + Formatters.integer(limit) + unit);
        if (primary.resource() != pillKind) {
            pillKind = primary.resource();
            pill.requestLayout();
        }
        pill.setVisible(true);
    }

    /** Places the pill on the outer edge of the alerted segment, kept inside the card. */
    private final class CalloutLayer extends Pane {

        CalloutLayer() {
            getChildren().add(pill);
            setPickOnBounds(false);
        }

        @Override
        protected void layoutChildren() {
            double pw = pill.prefWidth(-1);
            double ph = pill.prefHeight(pw);
            ResourceKind kind = pillKind == null ? ResourceKind.GPU : pillKind;
            double angle = Math.toRadians(DonutRingChart.midAngle(kind));
            double r = RING_SIZE / 2 - 14;
            double cx = getWidth() / 2 + Math.sin(angle) * r;
            double cy = getHeight() / 2 - Math.cos(angle) * r;
            double x = Math.max(-8, Math.min(getWidth() + 40 - pw, cx - pw / 2));
            double y = Math.max(0, Math.min(getHeight() - ph, cy - ph / 2));
            pill.resizeRelocate(snapPositionX(x), snapPositionY(y), pw, ph);
        }
    }
}
