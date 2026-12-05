package br.dev.dowglas.monitor.modules.disk.domain;

import br.dev.dowglas.monitor.core.domain.Metric;

/** Pure math for disk counters between two readings. */
public final class DiskRates {

    private DiskRates() {
    }

    /** Active time %: busy milliseconds over elapsed milliseconds, clamped to 0..100. */
    public static double activePercent(long busyMsBefore, long busyMsNow, double elapsedMs) {
        if (elapsedMs <= 0 || busyMsNow < busyMsBefore) {
            return Metric.ABSENT;
        }
        return Metric.clampPercent((busyMsNow - busyMsBefore) * 100.0 / elapsedMs);
    }

    /** Bytes per second between two cumulative byte counters (counter reset gives absent). */
    public static double perSecond(long before, long now, double elapsedMs) {
        if (elapsedMs <= 0 || now < before) {
            return Metric.ABSENT;
        }
        return (now - before) * 1000.0 / elapsedMs;
    }

    /** Drops driver noise from model names: "KINGSTON SKC3000S1024G (Standard disk drives)" → "KINGSTON SKC3000S1024G". */
    public static String cleanModel(String model) {
        if (model == null) {
            return "";
        }
        int paren = model.indexOf(" (");
        return (paren > 0 ? model.substring(0, paren) : model).strip();
    }
}
