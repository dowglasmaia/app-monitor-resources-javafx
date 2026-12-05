package br.dev.dowglas.monitor.core.domain;

/**
 * Primitive "value or absent" convention: an absent metric is {@link Double#NaN}.
 * Keeps samples allocation-free (no {@code Optional<Double>} boxing on every tick).
 */
public final class Metric {

    public static final double ABSENT = Double.NaN;

    private Metric() {
    }

    public static boolean isPresent(double value) {
        return !Double.isNaN(value);
    }

    public static double orElse(double value, double fallback) {
        return Double.isNaN(value) ? fallback : value;
    }

    /** Sensors often report 0 when they cannot read; treat non-positive readings as absent. */
    public static double positiveOrAbsent(double value) {
        return value > 0 && Double.isFinite(value) ? value : ABSENT;
    }

    public static double clampPercent(double value) {
        if (Double.isNaN(value)) {
            return ABSENT;
        }
        return Math.max(0, Math.min(100, value));
    }

    /** Percentage of part over total, or absent when total is unknown. */
    public static double percentOf(double part, double total) {
        if (Double.isNaN(part) || Double.isNaN(total) || total <= 0) {
            return ABSENT;
        }
        return clampPercent(part * 100.0 / total);
    }
}
