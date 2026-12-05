package br.dev.dowglas.monitor.core.settings;

import br.dev.dowglas.monitor.core.domain.AlertKind;
import br.dev.dowglas.monitor.core.domain.AlertLimits;
import br.dev.dowglas.monitor.core.domain.RingBuffer;

import java.util.List;

/**
 * User settings persisted as JSON. Always pass through {@link #sanitized()} after reading
 * from disk: missing or out-of-range fields fall back to safe values.
 */
public record Settings(int intervalMs, int historyMinutes, AlertLimits limits) {

    public static final List<Integer> INTERVALS_MS = List.of(500, 1000, 2000, 5000);
    public static final int MIN_HISTORY_MINUTES = 1;
    public static final int MAX_HISTORY_MINUTES = 10;

    public static final Settings DEFAULTS = new Settings(1000, 5, AlertLimits.DEFAULTS);

    public Settings withInterval(int ms) {
        return new Settings(ms, historyMinutes, limits).sanitized();
    }

    public Settings withHistoryMinutes(int minutes) {
        return new Settings(intervalMs, minutes, limits).sanitized();
    }

    public Settings withLimit(AlertKind kind, double value) {
        AlertLimits base = limits == null ? AlertLimits.DEFAULTS : limits;
        return new Settings(intervalMs, historyMinutes, base.with(kind, value)).sanitized();
    }

    /** Points per chart for the current interval and history. */
    public int historyCapacity() {
        return RingBuffer.capacityFor(historyMinutes, intervalMs);
    }

    public Settings sanitized() {
        int interval = INTERVALS_MS.contains(intervalMs) ? intervalMs : nearestInterval(intervalMs);
        int history = historyMinutes <= 0
                ? DEFAULTS.historyMinutes()
                : Math.max(MIN_HISTORY_MINUTES, Math.min(MAX_HISTORY_MINUTES, historyMinutes));
        AlertLimits l = limits == null ? AlertLimits.DEFAULTS : limits;
        for (AlertKind kind : AlertKind.values()) {
            l = l.with(kind, clampLimit(kind, l.limitFor(kind)));
        }
        return new Settings(interval, history, l);
    }

    private static int nearestInterval(int ms) {
        if (ms <= 0) {
            return DEFAULTS.intervalMs();
        }
        int best = INTERVALS_MS.get(0);
        for (int candidate : INTERVALS_MS) {
            if (Math.abs(candidate - ms) < Math.abs(best - ms)) {
                best = candidate;
            }
        }
        return best;
    }

    private static double clampLimit(AlertKind kind, double value) {
        if (Double.isNaN(value) || value <= 0) {
            return AlertLimits.DEFAULTS.limitFor(kind);
        }
        return Math.max(kind.min(), Math.min(kind.max(), Math.round(value)));
    }
}
