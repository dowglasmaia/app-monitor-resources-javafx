package br.dev.dowglas.monitor.core.ui;

import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/** Big number + unit + caption, as in the resource cards ("38 %" / "4,29 GHz · 62 °C"). */
public final class CardValue extends VBox {

    private static final PseudoClass ALERT = PseudoClass.getPseudoClass("alert");

    private final Label value = new Label(Formatters.ABSENT);
    private final Label unit = new Label();
    private final Label caption = new Label();

    public CardValue(String unitText) {
        getStyleClass().add("card-value");
        value.getStyleClass().add("card-number");
        unit.getStyleClass().add("card-unit");
        caption.getStyleClass().add("card-caption");
        unit.setText(unitText);
        HBox row = new HBox(4, value, unit);
        row.setAlignment(Pos.BASELINE_LEFT);
        getChildren().addAll(row, caption);
        setSpacing(6);
    }

    public void setValue(String text) {
        if (!text.equals(value.getText())) {
            value.setText(text);
        }
    }

    public void setUnit(String text) {
        if (!text.equals(unit.getText())) {
            unit.setText(text);
        }
    }

    public void setCaption(String text) {
        if (!text.equals(caption.getText())) {
            caption.setText(text);
        }
    }

    public void setAlert(boolean alert) {
        pseudoClassStateChanged(ALERT, alert);
    }
}
