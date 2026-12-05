package br.dev.dowglas.monitor.core.module;

import br.dev.dowglas.monitor.core.domain.ResourceKind;

import java.util.List;

/**
 * One monitored resource packaged as a module: its probe (real or mock), the history it keeps
 * and its view. Adding a resource means creating a package under {@code modules} and registering
 * one instance in the {@code AppContext}.
 */
public interface ResourceModule {

    ResourceKind kind();

    /** Whether the resource gets a card on the dashboard (the JVM module lives in the footer). */
    default boolean showsCard() {
        return true;
    }

    ResourceProbe createProbe(ProbeContext context);

    List<HistorySeries> historySeries();

    ResourceView createView(ViewContext context);
}
