package br.dev.dowglas.monitor.shell;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.CacheHint;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

/**
 * Panel below the cards that shows the selected resource's detail. Switching fades and slides the
 * new content in (180 ms); the node is cached as a bitmap only while the transition runs.
 */
final class DetailHost extends StackPane {

    static final Duration TRANSITION = Duration.millis(180);

    private final ScrollPane scroll = new ScrollPane();
    private ParallelTransition running;
    private boolean animate = true;

    DetailHost() {
        getStyleClass().add("panel");
        getStyleClass().add("detail-host");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setFocusTraversable(false);
        getChildren().add(scroll);
    }

    /** Disables the transition (window hidden, snapshot tests). */
    void setAnimate(boolean animate) {
        this.animate = animate;
    }

    void show(Node detail) {
        if (running != null) {
            running.stop();
            finish(scroll.getContent());
        }
        scroll.setContent(detail);
        scroll.setVvalue(0);
        if (detail == null || !animate) {
            return;
        }
        detail.setOpacity(0);
        detail.setTranslateY(8);
        detail.setCache(true);
        detail.setCacheHint(CacheHint.SPEED);
        FadeTransition fade = new FadeTransition(TRANSITION, detail);
        fade.setToValue(1);
        TranslateTransition slide = new TranslateTransition(TRANSITION, detail);
        slide.setToY(0);
        slide.setInterpolator(Interpolator.EASE_OUT);
        running = new ParallelTransition(fade, slide);
        running.setOnFinished(e -> {
            finish(detail);
            running = null;
        });
        running.play();
    }

    private static void finish(Node node) {
        if (node != null) {
            node.setOpacity(1);
            node.setTranslateY(0);
            node.setCache(false);
        }
    }
}
