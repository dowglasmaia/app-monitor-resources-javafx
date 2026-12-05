package br.dev.dowglas.monitor.modules.cpu.ui;

import br.dev.dowglas.monitor.core.ui.Formatters;
import br.dev.dowglas.monitor.core.ui.Theme;
import br.dev.dowglas.monitor.core.ui.chart.UsageBar;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Grid of logical-thread tiles (10 per row); tiles above the CPU limit turn yellow ("alto"). */
public final class CoreGrid extends GridPane {

    private static final int COLUMNS = 10;
    private static final PseudoClass HIGH = PseudoClass.getPseudoClass("alert");

    private Tile[] tiles = new Tile[0];

    public CoreGrid() {
        getStyleClass().add("core-grid");
        setHgap(8);
        setVgap(8);
        for (int i = 0; i < COLUMNS; i++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(100.0 / COLUMNS);
            c.setHgrow(Priority.ALWAYS);
            getColumnConstraints().add(c);
        }
    }

    public void update(double[] loads, double limit) {
        if (loads.length != tiles.length) {
            rebuild(loads.length);
        }
        for (int i = 0; i < loads.length; i++) {
            tiles[i].set(loads[i], loads[i] > limit);
        }
    }

    private void rebuild(int count) {
        getChildren().clear();
        tiles = new Tile[count];
        for (int i = 0; i < count; i++) {
            tiles[i] = new Tile("T" + i);
            add(tiles[i], i % COLUMNS, i / COLUMNS);
        }
    }

    private static final class Tile extends VBox {
        private final Label value = new Label(Formatters.ABSENT);
        private final Label high = new Label("alto");
        private final UsageBar bar = new UsageBar(Theme.CPU, 4);
        private boolean isHigh;

        Tile(String name) {
            getStyleClass().add("core-tile");
            Label label = new Label(name);
            label.getStyleClass().add("core-name");
            high.getStyleClass().add("core-high");
            high.setVisible(false);
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox top = new HBox(label, spacer, high);
            top.setAlignment(Pos.CENTER_LEFT);
            value.getStyleClass().add("core-value");
            getChildren().addAll(top, value, bar);
            setSpacing(3);
        }

        void set(double load, boolean nowHigh) {
            String text = Formatters.integer(load) + "%";
            if (!text.equals(value.getText())) {
                value.setText(text);
            }
            bar.set(load, nowHigh ? Theme.ALERT : Theme.CPU);
            if (nowHigh != isHigh) {
                isHigh = nowHigh;
                high.setVisible(nowHigh);
                pseudoClassStateChanged(HIGH, nowHigh);
            }
        }
    }
}
