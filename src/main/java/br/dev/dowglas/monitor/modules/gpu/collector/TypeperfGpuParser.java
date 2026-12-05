package br.dev.dowglas.monitor.modules.gpu.collector;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuReading;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Parses {@code typeperf} CSV for "GPU Engine(*engtype_3D)\Utilization Percentage" and
 * "GPU Adapter Memory(*)\Dedicated Usage". Usage is the sum of 3D engine utilization (capped at
 * 100); VRAM is the largest adapter's dedicated usage. Stateful: remembers the header columns.
 */
public final class TypeperfGpuParser {

    private enum Column { TIME, ENGINE, MEMORY, OTHER }

    private Column[] columns = new Column[0];

    /** Feeds one line; returns a reading for data lines, {@code null} otherwise. */
    public GpuReading accept(String line) {
        if (!line.startsWith("\"")) {
            return null;
        }
        List<String> cells = split(line);
        if (cells.isEmpty()) {
            return null;
        }
        if (cells.get(0).startsWith("(PDH-CSV")) {
            columns = new Column[cells.size()];
            columns[0] = Column.TIME;
            for (int i = 1; i < cells.size(); i++) {
                String c = cells.get(i).toLowerCase(Locale.ROOT);
                columns[i] = c.contains("gpu engine") ? Column.ENGINE
                        : c.contains("gpu adapter memory") && c.contains("dedicated usage") ? Column.MEMORY
                        : Column.OTHER;
            }
            return null;
        }
        if (columns.length == 0 || cells.size() != columns.length) {
            return null;
        }
        double usage = 0;
        boolean anyUsage = false;
        double memory = Metric.ABSENT;
        for (int i = 1; i < cells.size(); i++) {
            double v = number(cells.get(i));
            if (Double.isNaN(v)) {
                continue;
            }
            if (columns[i] == Column.ENGINE) {
                usage += v;
                anyUsage = true;
            } else if (columns[i] == Column.MEMORY && (Double.isNaN(memory) || v > memory)) {
                memory = v;
            }
        }
        return new GpuReading(anyUsage ? Math.min(100, usage) : Metric.ABSENT, memory, Metric.ABSENT, Metric.ABSENT, Metric.ABSENT);
    }

    private static double number(String s) {
        if (s.isBlank()) {
            return Metric.ABSENT;
        }
        try {
            return Double.parseDouble(s.replace(',', '.'));
        } catch (NumberFormatException e) {
            return Metric.ABSENT;
        }
    }

    static List<String> split(String line) {
        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < line.length()) {
            if (line.charAt(i) == '"') {
                int end = line.indexOf('"', i + 1);
                if (end < 0) {
                    break;
                }
                out.add(line.substring(i + 1, end));
                i = end + 1;
            } else {
                i++;
            }
        }
        return out;
    }
}
