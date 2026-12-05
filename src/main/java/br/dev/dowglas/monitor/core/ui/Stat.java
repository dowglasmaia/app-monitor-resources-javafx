package br.dev.dowglas.monitor.core.ui;

import javafx.css.PseudoClass;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

/** Small label over a monospaced value ("Frequência atual / 4,29 GHz"). */
public final class Stat extends VBox {

    private static final PseudoClass ALERT = PseudoClass.getPseudoClass("alert");
    private static final PseudoClass ACCENT = PseudoClass.getPseudoClass("accent");

    private final Label value = new Label(Formatters.ABSENT);

    public Stat(String label) {
        Label caption = new Label(label);
        caption.getStyleClass().add("stat-label");
        value.getStyleClass().add("stat-value");
        getStyleClass().add("stat");
        getChildren().addAll(caption, value);
        setSpacing(6);
    }

    public void setValue(String text) {
        if (!text.equals(value.getText())) {
            value.setText(text);
        }
    }

    public void setAlert(boolean alert) {
        pseudoClassStateChanged(ALERT, alert);
    }

    /** Colors the caption with the resource accent (used for the "Uso" stat). */
    public void setAccent(boolean accent) {
        pseudoClassStateChanged(ACCENT, accent);
    }
}
