package br.dev.dowglas.monitor.core.ui;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.shape.SVGPath;

/** Line icons drawn on a 24×24 grid (own drawings, stroke only). */
public final class Icons {

    public static final String CPU = "M6 6h12v12H6z M9.5 9.5h5v5h-5z M9 2.5v3 M15 2.5v3 M9 18.5v3 M15 18.5v3 M2.5 9h3 M2.5 15h3 M18.5 9h3 M18.5 15h3";
    public static final String MEMORY = "M2.5 8h19v8h-19z M6.5 11v2 M10 11v2 M14 11v2 M17.5 11v2 M5 16v3 M19 16v3";
    public static final String DISK = "M3 13h18v6H3z M4 13l3-8h10l3 8 M7 16.2h.01 M11 16.2h6";
    public static final String NETWORK = "M8 20V4 M4 8l4-4 4 4 M16 4v16 M12 16l4 4 4-4";
    public static final String GPU = "M2.5 6.5h19v11h-19z M6 17.5v3 M10 17.5v3 M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0 M18 9.5v5";
    public static final String GAMEPAD = "M7 8.5h10a4.5 4.5 0 0 1 0 9h-1.5l-2-2h-3l-2 2H7a4.5 4.5 0 0 1 0-9z M8.5 11v3.5 M6.75 12.75h3.5 M15.5 12h.01 M17.5 14h.01";
    public static final String ACTIVITY = "M2.5 12h4l3-8 5 16 3-8h4";
    public static final String GAUGE = "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0 M12 12l4-3.5 M12 3v2 M3 12h2 M19 12h2";
    public static final String SLIDERS = "M4 7h9 M17 7h3 M15 5v4 M4 17h3 M11 17h9 M9 15v4";
    public static final String COFFEE = "M5 9h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5z M16 10h1.5a2.5 2.5 0 0 1 0 5H16 M8 3v3 M11 3v3";

    private Icons() {
    }

    public static String forKind(ResourceKind kind) {
        return switch (kind) {
            case CPU -> CPU;
            case MEMORY -> MEMORY;
            case DISK -> DISK;
            case NETWORK -> NETWORK;
            case GPU -> GPU;
            case FPS -> GAMEPAD;
            case JVM -> COFFEE;
        };
    }

    /** Stroke icon of {@code size} px. */
    public static Node icon(String path, Color color, double size) {
        SVGPath svg = new SVGPath();
        svg.setContent(path);
        svg.setFill(Color.TRANSPARENT);
        svg.setStroke(color);
        svg.setStrokeWidth(1.7);
        svg.setStrokeLineCap(StrokeLineCap.ROUND);
        svg.setStrokeLineJoin(StrokeLineJoin.ROUND);
        double scale = size / 24.0;
        svg.setScaleX(scale);
        svg.setScaleY(scale);
        StackPane box = new StackPane(new Group(svg));
        box.setMinSize(size, size);
        box.setPrefSize(size, size);
        box.setMaxSize(size, size);
        box.setMouseTransparent(true);
        return box;
    }

    /** Icon inside the rounded square tile used by card and panel headers. */
    public static Node tile(String path, Color color) {
        StackPane tile = new StackPane(icon(path, color, 16));
        tile.getStyleClass().add("icon-tile");
        return tile;
    }
}
