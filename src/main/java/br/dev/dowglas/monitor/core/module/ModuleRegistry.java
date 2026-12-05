package br.dev.dowglas.monitor.core.module;

import java.util.List;

/** Ordered list of modules; card order follows registration order. */
public record ModuleRegistry(List<ResourceModule> modules) {

    public ModuleRegistry {
        modules = List.copyOf(modules);
    }

    public List<ResourceModule> cards() {
        return modules.stream().filter(ResourceModule::showsCard).toList();
    }

    public List<ResourceModule> footer() {
        return modules.stream().filter(m -> !m.showsCard()).toList();
    }

    public List<HistorySeries> allSeries() {
        return modules.stream().flatMap(m -> m.historySeries().stream()).toList();
    }
}
