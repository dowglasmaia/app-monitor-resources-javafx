package br.dev.dowglas.monitor.core.ui.chart;

import br.dev.dowglas.monitor.core.domain.RingBuffer;
import br.dev.dowglas.monitor.core.module.ChartSpec;
import br.dev.dowglas.monitor.core.settings.Settings;
import br.dev.dowglas.monitor.core.ui.Formatters;
import br.dev.dowglas.monitor.core.ui.HistoryStore;
import br.dev.dowglas.monitor.core.ui.Theme;
import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/** Time series line/area chart drawn on a canvas; newest point on the right edge. */
public final class LineAreaChart extends CanvasRegion {

    private static final double LEFT = 46;
    private static final double RIGHT = 6;
    private static final double TOP = 8;
    private static final double BOTTOM = 22;
    private static final Color GRID = Color.web("#232B3D");

    private final Font labelFont = Font.font(Theme.NUMBER_FONT, FontWeight.NORMAL, 10);
    private ChartSpec spec;
    private HistoryStore history;
    private Settings settings;

    public void show(ChartSpec spec, HistoryStore history, Settings settings) {
        this.spec = spec;
        this.history = history;
        this.settings = settings;
        redraw();
    }

    @Override
    protected void draw(GraphicsContext g, double w, double h) {
        if (spec == null || history == null) {
            return;
        }
        double left = LEFT;
        double right = w - RIGHT;
        double top = TOP;
        double bottom = h - BOTTOM;
        double plotW = right - left;
        double plotH = bottom - top;
        if (plotW <= 10 || plotH <= 10) {
            return;
        }
        double max = Double.isNaN(spec.fixedMax()) ? autoMax() : spec.fixedMax();

        // grid + y labels
        g.setFont(labelFont);
        g.setTextBaseline(VPos.CENTER);
        g.setTextAlign(TextAlignment.LEFT);
        g.setLineWidth(1);
        double[] ticks = {max, max / 2, 0};
        for (int i = 0; i < ticks.length; i++) {
            double y = Math.round(yOf(ticks[i], max, top, plotH)) + 0.5;
            g.setStroke(GRID);
            g.setLineDashes();
            g.strokeLine(left, y, right, y);
            g.setFill(Theme.TEXT_2);
            String label = ticks[i] == Math.rint(ticks[i]) ? Formatters.integer(ticks[i]) : Formatters.compact(ticks[i]);
            if (i == 0) {
                label = "%".equals(spec.axisUnit()) ? label + "%" : label;
            }
            g.fillText(label, 4, y);
            if (i == 0 && !"%".equals(spec.axisUnit()) && !spec.axisUnit().isEmpty()) {
                g.fillText(spec.axisUnit(), 4, y + 11);
            }
        }

        // alert limit
        if (spec.limit() != null && settings != null) {
            double limit = spec.limit().applyAsDouble(settings);
            if (!Double.isNaN(limit) && limit <= max) {
                double y = Math.round(yOf(limit, max, top, plotH)) + 0.5;
                g.setStroke(Theme.ALERT.deriveColor(0, 1, 1, 0.75));
                g.setLineWidth(1.2);
                g.setLineDashes(4, 4);
                g.strokeLine(left, y, right, y);
                g.setLineDashes();
            }
        }

        // series: draw secondary lines first so the main one stays on top
        for (int s = spec.lines().size() - 1; s >= 0; s--) {
            ChartSpec.Line line = spec.lines().get(s);
            drawSeries(g, history.buffer(line.seriesKey()), line, max, left, right, top, plotH, bottom);
        }

        // x labels
        g.setFill(Theme.TEXT_2);
        g.setTextBaseline(VPos.BOTTOM);
        g.setTextAlign(TextAlignment.LEFT);
        int minutes = settings == null ? 0 : settings.historyMinutes();
        g.fillText("-" + minutes + " min", left, h - 2);
        g.setTextAlign(TextAlignment.RIGHT);
        g.fillText("agora", right, h - 2);
    }

    private void drawSeries(GraphicsContext g, RingBuffer buffer, ChartSpec.Line line, double max,
                            double left, double right, double top, double plotH, double bottom) {
        int n = buffer.size();
        if (n < 2) {
            return;
        }
        int capacity = Math.max(2, history.capacity());
        double step = (right - left) / (capacity - 1);
        if (line.filled()) {
            g.setFill(new LinearGradient(0, top, 0, bottom, false, CycleMethod.NO_CYCLE,
                    new Stop(0, line.color().deriveColor(0, 1, 1, 0.32)),
                    new Stop(1, line.color().deriveColor(0, 1, 1, 0.02))));
            int i = 0;
            while (i < n) {
                while (i < n && Double.isNaN(buffer.get(i))) {
                    i++;
                }
                if (i >= n) {
                    break;
                }
                int start = i;
                g.beginPath();
                g.moveTo(xOf(start, n, right, step), bottom);
                while (i < n && !Double.isNaN(buffer.get(i))) {
                    g.lineTo(xOf(i, n, right, step), yOf(Math.min(buffer.get(i), max), max, top, plotH));
                    i++;
                }
                g.lineTo(xOf(i - 1, n, right, step), bottom);
                g.closePath();
                g.fill();
            }
        }
        g.setStroke(line.color());
        g.setLineWidth(1.6);
        g.setLineDashes();
        boolean drawing = false;
        g.beginPath();
        for (int i = 0; i < n; i++) {
            double v = buffer.get(i);
            if (Double.isNaN(v)) {
                drawing = false;
                continue;
            }
            double x = xOf(i, n, right, step);
            double y = yOf(Math.min(v, max), max, top, plotH);
            if (drawing) {
                g.lineTo(x, y);
            } else {
                g.moveTo(x, y);
                drawing = true;
            }
        }
        g.stroke();
    }

    private static double xOf(int index, int size, double right, double step) {
        return right - (size - 1 - index) * step;
    }

    private static double yOf(double value, double max, double top, double plotH) {
        return top + plotH - Math.max(0, value) / max * plotH;
    }

    private double autoMax() {
        double max = 0;
        for (ChartSpec.Line line : spec.lines()) {
            double m = history.buffer(line.seriesKey()).max();
            if (!Double.isNaN(m)) {
                max = Math.max(max, m);
            }
        }
        return niceCeil(Math.max(max * 1.15, 10));
    }

    /** Rounds up to 1, 2, 2.5 or 5 × 10^k (axis maximum). */
    public static double niceCeil(double value) {
        if (value <= 0 || Double.isNaN(value)) {
            return 1;
        }
        double exp = Math.pow(10, Math.floor(Math.log10(value)));
        double f = value / exp;
        double nice = f <= 1 ? 1 : f <= 2 ? 2 : f <= 2.5 ? 2.5 : f <= 5 ? 5 : 10;
        return nice * exp;
    }
}
