package br.dev.dowglas.monitor.core.domain;

import java.util.EnumSet;

/**
 * Evaluates alert rules with hysteresis: an alert starts above the limit and only clears
 * when the value falls {@link #HYSTERESIS} points below it, so a value hovering on the
 * limit does not blink. Holds the previous state; use from one thread.
 */
public final class AlertEvaluator {

    public static final double HYSTERESIS = 3.0;

    private final EnumSet<AlertKind> active = EnumSet.noneOf(AlertKind.class);

    public AlertState evaluate(Snapshot snapshot, AlertLimits limits) {
        for (AlertKind kind : AlertKind.values()) {
            double value = kind.read(snapshot);
            double limit = limits.limitFor(kind);
            if (Double.isNaN(value)) {
                active.remove(kind);
            } else if (value > limit) {
                active.add(kind);
            } else if (value < limit - HYSTERESIS) {
                active.remove(kind);
            }
        }
        return active.isEmpty() ? AlertState.NONE : new AlertState(active);
    }

    public void reset() {
        active.clear();
    }
}
