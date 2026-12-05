package br.dev.dowglas.monitor.app;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.platform.AppPaths;
import br.dev.dowglas.monitor.core.ui.Fonts;
import br.dev.dowglas.monitor.shell.DashboardView;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/**
 * Renders the real dashboard in demo mode at 1440×960, selects every card and opens the drawer,
 * and writes PNGs to {@code target/ui/} for a side-by-side check against the design template.
 * Fails on exceptions or if a node lies outside the scene. Skipped without a display.
 */
@Tag("ui")
class DashboardSnapshotTest {

    private static final Path OUT = Path.of("target", "ui");
    private static final double W = DashboardView.WIDTH;
    private static final double H = DashboardView.HEIGHT;

    @TempDir
    static Path home;

    private static AppContext context;
    private static Stage stage;
    private static DashboardView view;

    @BeforeAll
    static void startFx() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "sem display");
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException alreadyStarted) {
            // toolkit already running in this JVM
        }
        Platform.setImplicitExit(false);
        Files.createDirectories(OUT);
        onFx(() -> {
            Fonts.load();
            context = new AppContext(true, Platform::runLater, new AppPaths(home, home.resolve("third-party")));
            context.viewModel().updateSettings(s -> s.withInterval(500));
            view = new DashboardView(context.viewModel(), context.registry(), context.viewContext());
            view.setAnimationsEnabled(false);
            Scene scene = new Scene(view, W, H);
            scene.getStylesheets().add(DashboardSnapshotTest.class.getResource("/css/theme.css").toExternalForm());
            stage = new Stage();
            stage.setScene(scene);
            stage.setResizable(false);
            stage.show();
            context.start();
            return null;
        });
        Thread.sleep(9_000); // let the demo history fill and the GPU alert kick in
    }

    @AfterAll
    static void stopFx() throws Exception {
        if (stage != null) {
            onFx(() -> {
                stage.close();
                return null;
            });
        }
        if (context != null) {
            context.close();
        }
    }

    @Test
    void capturesEveryResourceAndTheDrawer() throws Exception {
        List<String> written = new ArrayList<>();
        for (ResourceKind kind : List.of(ResourceKind.CPU, ResourceKind.MEMORY, ResourceKind.DISK,
                ResourceKind.NETWORK, ResourceKind.GPU, ResourceKind.FPS)) {
            onFx(() -> {
                context.viewModel().selectedProperty().set(kind);
                return null;
            });
            Thread.sleep(700);
            written.add(capture("overview-" + kind.name().toLowerCase()));
            List<String> outside = onFx(() -> nodesOutsideScene(view));
            assertThat(outside).as("nós fora da cena com %s selecionado", kind).isEmpty();
        }
        onFx(() -> {
            context.viewModel().drawerOpenProperty().set(true);
            return null;
        });
        Thread.sleep(800);
        written.add(capture("settings-drawer"));
        onFx(() -> {
            context.viewModel().drawerOpenProperty().set(false);
            return null;
        });

        assertThat(written).allSatisfy(f -> assertThat(OUT.resolve(f)).exists());
        assertThat(context.viewModel().latest()).isNotNull();
        assertThat(context.viewModel().history().buffer("cpu.total").size()).isGreaterThan(5);
    }

    private static String capture(String name) throws Exception {
        WritableImage image = onFx(() -> stage.getScene().snapshot(null));
        String file = name + ".png";
        ImageIO.write(toBuffered(image), "png", OUT.resolve(file).toFile());
        return file;
    }

    private static BufferedImage toBuffered(WritableImage image) {
        int w = (int) image.getWidth();
        int h = (int) image.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        PixelReader reader = image.getPixelReader();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                out.setRGB(x, y, reader.getArgb(x, y));
            }
        }
        return out;
    }

    /** Visible, managed nodes whose scene bounds leave the 1440×960 scene (1 px tolerance). */
    private static List<String> nodesOutsideScene(Parent root) {
        List<String> outside = new ArrayList<>();
        collect(root, outside);
        return outside;
    }

    private static void collect(Node node, List<String> outside) {
        if (!node.isVisible() || !node.isManaged()) {
            return;
        }
        if (node.getStyleClass().contains("drawer") || node.getStyleClass().contains("drawer-veil")) {
            return; // the closed drawer sits off-screen on purpose
        }
        Bounds b = node.localToScene(node.getLayoutBounds());
        if (b.getWidth() > 0 && (b.getMinX() < -1 || b.getMinY() < -1 || b.getMaxX() > W + 1 || b.getMaxY() > H + 1)) {
            outside.add(node.getClass().getSimpleName() + node.getStyleClass() + " " + b);
            return;
        }
        if (node instanceof javafx.scene.control.ScrollPane) {
            return; // scrolled content may extend beyond the viewport
        }
        if (node instanceof Parent p) {
            for (Node child : p.getChildrenUnmodifiable()) {
                collect(child, outside);
            }
        }
    }

    private static <T> T onFx(Callable<T> action) throws Exception {
        CompletableFuture<T> future = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                future.complete(action.call());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        });
        return future.get(10, TimeUnit.SECONDS);
    }
}
