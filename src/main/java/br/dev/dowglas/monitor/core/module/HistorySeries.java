package br.dev.dowglas.monitor.core.module;

import br.dev.dowglas.monitor.core.domain.Snapshot;

import java.util.function.ToDoubleFunction;

/** A time series kept for the line chart; {@code extractor} returns NaN when absent. */
public record HistorySeries(String key, ToDoubleFunction<Snapshot> extractor) {
}
