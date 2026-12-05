package br.dev.dowglas.monitor.core.ui.chart;

import br.dev.dowglas.monitor.core.ui.Theme;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/** Horizontal bar split into proportional colored segments (memory: in use / cached / free). */
public final class SegmentedBar extends CanvasRegion {

    private double[] fractions = new double[0];
    private Color[] colors = new Color[0];

    public SegmentedBar(double height) {
        setMinHeight(height);
        setPrefHeight(height);
        setMaxHeight(height);
    }

    public void setSegments(double[] fractions, Color[] colors) {
        this.fractions = fractions.clone();
        this.colors = colors.clone();
        redraw();
    }

    @Override
    protected void draw(GraphicsContext g, double w, double h) {
        g.save();
        roundRectPath(g, 0, 0, w, h, h / 2);
        g.clip();
        g.setFill(Theme.LINE);
        g.fillRect(0, 0, w, h);
        double x = 0;
        for (int i = 0; i < fractions.length; i++) {
            double f = Double.isNaN(fractions[i]) ? 0 : Math.max(0, fractions[i]);
            double segW = Math.min(w - x, w * f);
            if (segW <= 0) {
                continue;
            }
            g.setFill(colors[i]);
            g.fillRect(x, 0, segW, h);
            x += segW;
        }
        g.restore();
    }
}
