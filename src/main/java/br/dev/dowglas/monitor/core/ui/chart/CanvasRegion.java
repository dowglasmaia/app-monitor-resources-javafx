package br.dev.dowglas.monitor.core.ui.chart;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;

/**
 * Region backed by a single {@link Canvas}: drawing is explicit ({@link #redraw()}), so nothing is
 * re-rendered unless data actually changed. Cheaper than a scene graph of many shapes for charts.
 */
public abstract class CanvasRegion extends Region {

    private final Canvas canvas = new Canvas();
    private boolean drawSuspended;

    protected CanvasRegion() {
        getChildren().add(canvas);
    }

    @Override
    protected void layoutChildren() {
        double w = snapSizeX(getWidth());
        double h = snapSizeY(getHeight());
        if (canvas.getWidth() != w || canvas.getHeight() != h) {
            canvas.setWidth(w);
            canvas.setHeight(h);
            redraw();
        }
    }

    /** Skips drawing while the window is minimized. */
    public void setDrawSuspended(boolean suspended) {
        boolean resume = drawSuspended && !suspended;
        drawSuspended = suspended;
        if (resume) {
            redraw();
        }
    }

    public final void redraw() {
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        if (drawSuspended || w <= 0 || h <= 0) {
            return;
        }
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, w, h);
        draw(g, w, h);
    }

    protected abstract void draw(GraphicsContext g, double w, double h);

    /** Rounded rectangle path (GraphicsContext has no roundRect path primitive). */
    protected static void roundRectPath(GraphicsContext g, double x, double y, double w, double h, double r) {
        double rr = Math.min(r, Math.min(w, h) / 2);
        g.beginPath();
        g.moveTo(x + rr, y);
        g.lineTo(x + w - rr, y);
        g.arcTo(x + w, y, x + w, y + rr, rr);
        g.lineTo(x + w, y + h - rr);
        g.arcTo(x + w, y + h, x + w - rr, y + h, rr);
        g.lineTo(x + rr, y + h);
        g.arcTo(x, y + h, x, y + h - rr, rr);
        g.lineTo(x, y + rr);
        g.arcTo(x, y, x + rr, y, rr);
        g.closePath();
    }
}
