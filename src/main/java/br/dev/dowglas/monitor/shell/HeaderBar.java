package br.dev.dowglas.monitor.shell;

import br.dev.dowglas.monitor.core.domain.AlertState;
import br.dev.dowglas.monitor.core.settings.Settings;
import br.dev.dowglas.monitor.core.ui.Formatters;
import br.dev.dowglas.monitor.core.ui.Icons;
import br.dev.dowglas.monitor.core.ui.Theme;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/** Title, live status, alert badge and the settings button. */
final class HeaderBar extends HBox {

    private static final String WARNING = "M12 3.5l9.5 16.5h-19z M12 10v4.5 M12 17.2h.01";

    private final Label subtitle = new Label();
    private final Button badge = new Button();
    private int shownInterval = -1;

    HeaderBar(DashboardViewModel vm) {
        getStyleClass().add("header-bar");
        Label title = new Label("Monitor de Recursos");
        title.getStyleClass().add("app-title");
        subtitle.getStyleClass().add("app-subtitle");
        Circle live = new Circle(3.5, Theme.GPU);
        HBox status = new HBox(7, live, subtitle);
        status.setAlignment(Pos.CENTER_LEFT);
        VBox texts = new VBox(3, title, status);

        badge.getStyleClass().add("alert-badge");
        badge.setGraphic(Icons.icon(WARNING, Theme.ALERT, 14));
        badge.setGraphicTextGap(8);
        badge.setManaged(false);
        badge.setVisible(false);
        badge.setOnAction(e -> vm.selectPrimaryAlert());

        Button settings = new Button("Configurações");
        settings.getStyleClass().add("ghost-button");
        settings.setGraphic(Icons.icon(Icons.SLIDERS, Color.web("#E8ECF4"), 15));
        settings.setOnAction(e -> vm.drawerOpenProperty().set(true));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        getChildren().addAll(Icons.tile(Icons.ACTIVITY, Theme.CPU), texts, spacer, badge, settings);
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(12);

        vm.settingsProperty().addListener((obs, old, s) -> showSettings(s));
        vm.alertsProperty().addListener((obs, old, a) -> showAlerts(a));
        showSettings(vm.settings());
        showAlerts(vm.alerts());
    }

    private void showSettings(Settings s) {
        if (s.intervalMs() != shownInterval) {
            shownInterval = s.intervalMs();
            subtitle.setText("Ao vivo · atualiza a cada " + Formatters.interval(s.intervalMs()));
        }
    }

    private void showAlerts(AlertState alerts) {
        boolean any = !alerts.isEmpty();
        badge.setVisible(any);
        badge.setManaged(any);
        badge.setText(alerts.headline());
    }
}
