package br.dev.dowglas.monitor.core.module;

import br.dev.dowglas.monitor.core.platform.AppPaths;
import br.dev.dowglas.monitor.core.platform.SystemInfoHolder;
import br.dev.dowglas.monitor.core.platform.lhm.LhmBridge;

import java.util.function.IntSupplier;

/** Shared services a module may use to build its probe. */
public record ProbeContext(boolean mock,
                           SystemInfoHolder system,
                           LhmBridge lhm,
                           AppPaths paths,
                           IntSupplier intervalMs) {
}
