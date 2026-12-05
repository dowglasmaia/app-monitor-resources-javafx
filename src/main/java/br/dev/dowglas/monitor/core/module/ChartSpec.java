package br.dev.dowglas.monitor.core.module;

import br.dev.dowglas.monitor.core.domain.Snapshot;
import br.dev.dowglas.monitor.core.settings.Settings;
import javafx.scene.paint.Color;

import java.util.List;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/**
 * How the overview line chart looks for one resource.
 *
 * @param title     e.g. "CPU · uso total"
 * @param lines     series to draw (first one is the main, filled)
 * @param fixedMax  y-axis maximum, or NaN to scale to the data
 * @param axisUnit  unit shown on the top y label ("%" or "Mb/s")
 * @param limit     alert limit line from settings, or {@code null}
 * @param headline  big number above the chart
 * @param headlineUnit unit after the big number
 */
public record ChartSpec(String title,
                        List<Line> lines,
                        double fixedMax,
                        String axisUnit,
                        ToDoubleFunction<Settings> limit,
                        Function<Snapshot, String> headline,
                        String headlineUnit) {

    public record Line(String seriesKey, String label, Color color, boolean filled) {
    }
}
