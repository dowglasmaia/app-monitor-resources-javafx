package br.dev.dowglas.monitor.core.ui;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/** Icon tile + title + optional subtitle at the top of a detail panel. */
public final class PanelHeader extends HBox {

    private final Label title = new Label();
    private final Label subtitle = new Label();

    public PanelHeader(String iconPath, Color color) {
        title.getStyleClass().add("panel-title");
        subtitle.getStyleClass().add("panel-subtitle");
        VBox texts = new VBox(2, title, subtitle);
        getChildren().addAll(Icons.tile(iconPath, color), texts);
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(12);
    }

    public void setTitle(String text) {
        if (!text.equals(title.getText())) {
            title.setText(text);
        }
    }

    public void setSubtitle(String text) {
        if (!text.equals(subtitle.getText())) {
            subtitle.setText(text);
        }
    }
}
