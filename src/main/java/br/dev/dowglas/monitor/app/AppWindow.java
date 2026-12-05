package br.dev.dowglas.monitor.app;

import br.dev.dowglas.monitor.core.platform.WindowsTitleBar;
import br.dev.dowglas.monitor.shell.DashboardView;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.stage.Screen;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.Objects;

/**
 * Fixed-size window: a 1440×960 scene, not resizable, centered on the usable area of the primary
 * screen. If the screen (after DPI scaling) is shorter than that, the height is capped to the
 * usable area and the whole dashboard scrolls vertically instead of being squeezed.
 */
final class AppWindow {

    static final String TITLE = "Monitor de Recursos";
    private static final double CHROME_ALLOWANCE = 40; // title bar + borders (logical px)
    private static final Logger log = LoggerFactory.getLogger(AppWindow.class);

    private AppWindow() {
    }

    static void show(Stage stage, DashboardView dashboard) {
        Rectangle2D area = Screen.getPrimary().getVisualBounds();
        double maxHeight = area.getHeight() - CHROME_ALLOWANCE;
        Parent root = dashboard;
        double sceneHeight = DashboardView.HEIGHT;
        if (maxHeight < DashboardView.HEIGHT) {
            ScrollPane scroll = new ScrollPane(dashboard);
            scroll.setFitToWidth(true);
            scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            scroll.getStyleClass().add("window-scroll");
            dashboard.setMinHeight(DashboardView.HEIGHT);
            root = scroll;
            sceneHeight = Math.floor(maxHeight);
        }
        double sceneWidth = Math.min(DashboardView.WIDTH + (root == dashboard ? 0 : 12), area.getWidth());
        Scene scene = new Scene(root, sceneWidth, sceneHeight, Color.web("#0A0D13"));
        String sceneSize = Math.round(sceneWidth) + "×" + Math.round(sceneHeight);
        scene.getStylesheets().add(Objects.requireNonNull(
                AppWindow.class.getResource("/css/theme.css"), "theme.css").toExternalForm());

        stage.setTitle(TITLE);
        stage.setScene(scene);
        stage.setResizable(false);
        loadIcon(stage);
        stage.iconifiedProperty().addListener((obs, was, iconified) -> dashboard.setSuspended(iconified));
        stage.setOnShown(e -> {
            stage.setX(area.getMinX() + Math.max(0, (area.getWidth() - stage.getWidth()) / 2));
            stage.setY(area.getMinY() + Math.max(0, (area.getHeight() - stage.getHeight()) / 2));
            // the native window gets its title a moment after onShown
            Platform.runLater(() -> WindowsTitleBar.applyDark(TITLE, 0x0A0D13));
            log.info("Janela {}×{} (cena {}) na área útil {}×{} · escala {}",
                    Math.round(stage.getWidth()), Math.round(stage.getHeight()), sceneSize,
                    Math.round(area.getWidth()), Math.round(area.getHeight()),
                    Screen.getPrimary().getOutputScaleX());
        });
        stage.show();
    }

    private static void loadIcon(Stage stage) {
        for (String size : new String[] {"16", "32", "48", "256"}) {
            try (InputStream in = AppWindow.class.getResourceAsStream("/icons/app-" + size + ".png")) {
                if (in != null) {
                    stage.getIcons().add(new Image(in));
                }
            } catch (Exception e) {
                log.debug("Ícone {} indisponível: {}", size, e.toString());
            }
        }
    }
}
