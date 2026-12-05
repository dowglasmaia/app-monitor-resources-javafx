package br.dev.dowglas.monitor.shell;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.ui.Icons;
import br.dev.dowglas.monitor.core.ui.Theme;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/** Clickable card: icon, resource name and the module's own card content. */
final class ResourceCard extends VBox {

    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");
    private static final PseudoClass ALERT = PseudoClass.getPseudoClass("alert");

    private final ResourceKind kind;
    private boolean alert;

    ResourceCard(ResourceKind kind, Node content, Runnable onSelect) {
        this.kind = kind;
        getStyleClass().add("resource-card");
        Color color = Theme.color(kind);
        setStyle("-accent: " + Theme.hex(color) + "; -accent-glow: " + rgba(color, 0.28) + ";");

        Label name = new Label(kind.label());
        name.getStyleClass().add("card-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox top = new HBox(10, Icons.tile(Icons.forKind(kind), color), name, spacer);
        top.setAlignment(Pos.CENTER_LEFT);

        getChildren().addAll(top, content);
        setSpacing(12);
        setFillWidth(true);
        setFocusTraversable(true);
        setAccessibleRole(AccessibleRole.BUTTON);
        setAccessibleText(kind.label());
        setOnMouseClicked(e -> onSelect.run());
        setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER || e.getCode() == KeyCode.SPACE) {
                onSelect.run();
                e.consume();
            }
        });
    }

    ResourceKind kind() {
        return kind;
    }

    void setSelected(boolean selected) {
        pseudoClassStateChanged(SELECTED, selected);
    }

    void setAlert(boolean value) {
        if (value != alert) {
            alert = value;
            pseudoClassStateChanged(ALERT, value);
        }
    }

    private static String rgba(Color c, double alpha) {
        return String.format(java.util.Locale.ROOT, "rgba(%d,%d,%d,%.2f)",
                (int) Math.round(c.getRed() * 255), (int) Math.round(c.getGreen() * 255),
                (int) Math.round(c.getBlue() * 255), alpha);
    }
}
