package br.dev.dowglas.monitor.core.ui.chart;

import br.dev.dowglas.monitor.core.ui.Theme;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/** Thin rounded progress bar (volume usage, thread load). */
public final class UsageBar extends CanvasRegion {

    private double percent;
    private Color color;

    public UsageBar(Color color, double height) {
        this.color = color;
        setMinHeight(height);
        setPrefHeight(height);
        setMaxHeight(height);
    }

    public void set(double percent, Color color) {
        double p = Double.isNaN(percent) ? 0 : Math.max(0, Math.min(100, percent));
        if (p != this.percent || !color.equals(this.color)) {
            this.percent = p;
            this.color = color;
            redraw();
        }
    }

    @Override
    protected void draw(GraphicsContext g, double w, double h) {
        g.setFill(Theme.LINE);
        roundRectPath(g, 0, 0, w, h, h / 2);
        g.fill();
        double fw = w * percent / 100;
        if (fw > 0.5) {
            g.setFill(color);
            roundRectPath(g, 0, 0, Math.max(fw, h), h, h / 2);
            g.fill();
        }
    }
}
