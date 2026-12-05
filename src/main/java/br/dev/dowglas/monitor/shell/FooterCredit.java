package br.dev.dowglas.monitor.shell;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.List;

/** Author credit on the left, footer modules (the Monitor's own JVM) on the right. */
final class FooterCredit extends HBox {

    static final String AUTHOR = "Dowglas Maia";
    static final String ROLE = "Engenheiro de Software";

    FooterCredit(List<Node> right) {
        Text prefix = new Text("Desenvolvido por ");
        prefix.getStyleClass().add("credit-text");
        Text name = new Text(AUTHOR);
        name.getStyleClass().add("credit-name");
        Text role = new Text(" · " + ROLE);
        role.getStyleClass().add("credit-text");
        TextFlow credit = new TextFlow(prefix, name, role);
        credit.setAccessibleText("Desenvolvido por " + AUTHOR + ", " + ROLE);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        getChildren().addAll(credit, spacer);
        getChildren().addAll(right);
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(16);
        getStyleClass().add("footer");
    }
}
