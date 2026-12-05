package br.dev.dowglas.monitor.core.ui.chart;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.ui.Theme;
import javafx.animation.AnimationTimer;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.StrokeLineCap;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Four-segment usage ring (CPU, Memória, Disco, GPU), one quadrant each, filled clockwise in
 * proportion to usage; a segment in alert is hatched. Value changes ease in with a short
 * {@link AnimationTimer} that stops as soon as the ring settles (no continuous animation).
 */
public final class DonutRingChart extends CanvasRegion {

    public static final List<ResourceKind> ORDER = List.of(
            ResourceKind.CPU, ResourceKind.MEMORY, ResourceKind.DISK, ResourceKind.GPU);

    private static final double GAP_DEG = 5;
    private static final double THICKNESS = 26;
    private static final Color RING = Color.web("#1E2536");

    /** Fixed-length ease-out: about 12 frames per change at 60 Hz, then the timer stops. */
    private static final long EASE_NANOS = 200_000_000L;
    /** Changes below this (percentage points, about one pixel on the ring) redraw once without easing. */
    private static final double ANIMATE_THRESHOLD = 1.0;

    private final double[] target = new double[4];
    private final double[] shown = new double[4];
    private final double[] from = new double[4];
    private final Set<ResourceKind> alerts = EnumSet.noneOf(ResourceKind.class);
    private final AnimationTimer easing = new AnimationTimer() {
        private long start;

        @Override
        public void start() {
            start = 0;
            super.start();
        }

        @Override
        public void handle(long now) {
            if (start == 0) {
                start = now;
            }
            double t = Math.min(1, (now - start) / (double) EASE_NANOS);
            double e = 1 - Math.pow(1 - t, 3);
            for (int i = 0; i < 4; i++) {
                shown[i] = from[i] + (target[i] - from[i]) * e;
            }
            redraw();
            if (t >= 1) {
                stop();
            }
        }
    };

    public void setValues(double cpu, double memory, double disk, double gpu, Set<ResourceKind> alerted) {
        double[] next = {cpu, memory, disk, gpu};
        boolean alertsChanged = !alerts.equals(alerted);
        double biggest = 0;
        for (int i = 0; i < 4; i++) {
            double v = Double.isNaN(next[i]) ? 0 : Math.max(0, Math.min(100, next[i]));
            biggest = Math.max(biggest, Math.abs(v - shown[i]));
            target[i] = v;
        }
        alerts.clear();
        alerts.addAll(alerted);
        if (biggest >= ANIMATE_THRESHOLD) {
            System.arraycopy(shown, 0, from, 0, 4);
            easing.start(); // restarts from the current position if a change arrives mid-ease
        } else if (biggest > 0 || alertsChanged) {
            easing.stop();
            System.arraycopy(target, 0, shown, 0, 4);
            redraw();
        }
    }

    /** Angle (degrees clockwise from 12 o'clock) of the middle of a segment, for placing callouts. */
    public static double midAngle(ResourceKind kind) {
        return ORDER.indexOf(kind) * 90 + 45;
    }

    @Override
    protected void draw(GraphicsContext g, double w, double h) {
        double size = Math.min(w, h);
        double cx = w / 2;
        double cy = h / 2;
        double outer = size / 2 - 12;
        double mid = outer - THICKNESS / 2;

        g.setLineCap(StrokeLineCap.BUTT);
        g.setStroke(RING);
        g.setLineWidth(1);
        g.strokeOval(cx - outer - 8, cy - outer - 8, (outer + 8) * 2, (outer + 8) * 2);
        double inner = outer - THICKNESS - 9;
        g.strokeOval(cx - inner, cy - inner, inner * 2, inner * 2);

        for (int i = 0; i < 4; i++) {
            ResourceKind kind = ORDER.get(i);
            Color color = Theme.color(kind);
            double start = i * 90 + GAP_DEG / 2;
            double span = 90 - GAP_DEG;
            // track
            g.setLineWidth(THICKNESS);
            g.setStroke(color.deriveColor(0, 0.55, 0.42, 0.55));
            strokeArc(g, cx, cy, mid, start, span);
            double fill = span * shown[i] / 100.0;
            if (fill <= 0.2) {
                continue;
            }
            if (alerts.contains(kind)) {
                drawHatched(g, cx, cy, outer, outer - THICKNESS, start, fill, color);
            } else {
                g.setStroke(color);
                strokeArc(g, cx, cy, mid, start, fill);
            }
        }
    }

    /** Arc given in clockwise degrees from 12 o'clock (JavaFX arcs are counter-clockwise from 3 o'clock). */
    private static void strokeArc(GraphicsContext g, double cx, double cy, double r, double cwStart, double cwSpan) {
        g.strokeArc(cx - r, cy - r, r * 2, r * 2, 90 - cwStart, -cwSpan, ArcType.OPEN);
    }

    private static void drawHatched(GraphicsContext g, double cx, double cy, double rOut, double rIn,
                                    double cwStart, double cwSpan, Color color) {
        g.save();
        g.beginPath();
        double a0 = Math.toRadians(cwStart);
        g.moveTo(cx + Math.sin(a0) * rOut, cy - Math.cos(a0) * rOut);
        g.arc(cx, cy, rOut, rOut, 90 - cwStart, -cwSpan);
        double a1 = Math.toRadians(cwStart + cwSpan);
        g.lineTo(cx + Math.sin(a1) * rIn, cy - Math.cos(a1) * rIn);
        g.arc(cx, cy, rIn, rIn, 90 - cwStart - cwSpan, cwSpan);
        g.closePath();
        g.clip();
        g.setFill(color.deriveColor(0, 1, 0.75, 0.75));
        g.fillRect(cx - rOut, cy - rOut, rOut * 2, rOut * 2);
        g.setStroke(color.brighter());
        g.setLineWidth(3);
        for (double d = -rOut * 2; d < rOut * 2; d += 7) {
            g.strokeLine(cx - rOut + d, cy + rOut, cx + rOut + d, cy - rOut);
        }
        g.restore();
    }
}
