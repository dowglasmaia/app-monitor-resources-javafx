package br.dev.dowglas.monitor.core.module;

import br.dev.dowglas.monitor.core.settings.Settings;

import java.util.function.Supplier;

/** What a module view may read. */
public record ViewContext(Supplier<Settings> settings) {
}
