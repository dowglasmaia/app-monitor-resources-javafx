package br.dev.dowglas.monitor.shell;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.Snapshot;
import br.dev.dowglas.monitor.core.module.ChartSpec;
import br.dev.dowglas.monitor.core.settings.Settings;
import br.dev.dowglas.monitor.core.ui.Formatters;
import br.dev.dowglas.monitor.core.ui.HistoryStore;
import br.dev.dowglas.monitor.core.ui.Icons;
import br.dev.dowglas.monitor.core.ui.Theme;
import br.dev.dowglas.monitor.core.ui.chart.CanvasRegion;
import br.dev.dowglas.monitor.core.ui.chart.LineAreaChart;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;

/** Line chart of the selected resource; its look comes from the module's {@link ChartSpec}. */
final class ChartCard extends VBox {

    private final LineAreaChart chart = new LineAreaChart();
    private final StackPane iconSlot = new StackPane();
    private final Label title = new Label();
    private final HBox legend = new HBox(16);
    private final Label headline = new Label(Formatters.ABSENT);
    private final Label headlineUnit = new Label();
    private ChartSpec spec;
    private int legendLimit = -1;

    ChartCard() {
        getStyleClass().add("panel");
        title.getStyleClass().add("panel-head");
        legend.setAlignment(Pos.CENTER_RIGHT);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox head = new HBox(10, iconSlot, title, spacer, legend);
        head.setAlignment(Pos.CENTER_LEFT);

        headline.getStyleClass().add("chart-headline");
        headlineUnit.getStyleClass().add("chart-headline-unit");
        HBox numbers = new HBox(6, headline, headlineUnit);
        numbers.setAlignment(Pos.BASELINE_LEFT);

        VBox.setVgrow(chart, Priority.ALWAYS);
        chart.setMinHeight(120);
        getChildren().addAll(head, numbers, chart);
        setSpacing(8);
    }

    CanvasRegion canvas() {
        return chart;
    }

    /** Switches to another resource's chart. */
    void select(ResourceKind kind, ChartSpec next, Settings settings) {
        spec = next;
        legendLimit = -1;
        iconSlot.getChildren().setAll(Icons.tile(Icons.forKind(kind), Theme.color(kind)));
        title.setText(next == null ? kind.label() : next.title());
        rebuildLegend(settings);
    }

    void update(Snapshot snap, HistoryStore history, Settings settings) {
        if (spec == null) {
            headline.setText(Formatters.ABSENT);
            headlineUnit.setText("");
            return;
        }
        headline.setText(spec.headline().apply(snap));
        headlineUnit.setText(spec.headlineUnit());
        if (spec.limit() != null && (int) spec.limit().applyAsDouble(settings) != legendLimit) {
            rebuildLegend(settings);
        }
        chart.show(spec, history, settings);
    }

    private void rebuildLegend(Settings settings) {
        legend.getChildren().clear();
        if (spec == null) {
            return;
        }
        for (ChartSpec.Line line : spec.lines()) {
            Rectangle swatch = new Rectangle(14, 3, line.color());
            swatch.setArcWidth(3);
            swatch.setArcHeight(3);
            legend.getChildren().add(item(swatch, line.label()));
        }
        if (spec.limit() != null) {
            legendLimit = (int) spec.limit().applyAsDouble(settings);
            Line dash = new Line(0, 0, 14, 0);
            dash.setStroke(Theme.ALERT);
            dash.setStrokeWidth(1.5);
            dash.getStrokeDashArray().setAll(4.0, 3.0);
            String unit = "%".equals(spec.axisUnit()) ? "%" : "";
            legend.getChildren().add(item(dash, "Limite " + legendLimit + unit));
        }
    }

    private static Node item(Node swatch, String text) {
        Label label = new Label(text);
        label.getStyleClass().add("legend-label");
        HBox box = new HBox(6, swatch, label);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }
}
