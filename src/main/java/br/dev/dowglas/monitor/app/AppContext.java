package br.dev.dowglas.monitor.app;

import br.dev.dowglas.monitor.core.module.ModuleRegistry;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.core.module.ViewContext;
import br.dev.dowglas.monitor.core.platform.AppPaths;
import br.dev.dowglas.monitor.core.platform.SystemInfoHolder;
import br.dev.dowglas.monitor.core.platform.lhm.LhmBridge;
import br.dev.dowglas.monitor.core.sampling.CoalescingPublisher;
import br.dev.dowglas.monitor.core.sampling.SamplingService;
import br.dev.dowglas.monitor.core.settings.Settings;
import br.dev.dowglas.monitor.core.settings.SettingsRepository;
import br.dev.dowglas.monitor.core.settings.SettingsService;
import br.dev.dowglas.monitor.core.ui.HistoryStore;
import br.dev.dowglas.monitor.modules.cpu.CpuModule;
import br.dev.dowglas.monitor.modules.disk.DiskModule;
import br.dev.dowglas.monitor.modules.fps.FpsModule;
import br.dev.dowglas.monitor.modules.gpu.GpuModule;
import br.dev.dowglas.monitor.modules.jvm.JvmModule;
import br.dev.dowglas.monitor.modules.memory.MemoryModule;
import br.dev.dowglas.monitor.modules.network.NetworkModule;
import br.dev.dowglas.monitor.shell.DashboardViewModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.Executor;

/**
 * Manual composition root (no DI framework): builds every service once, wires them and closes
 * them in reverse order. The only class that knows all modules.
 */
public final class AppContext implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AppContext.class);

    private final boolean mock;
    private final AppPaths paths;
    private final SettingsService settings;
    private final LhmBridge lhm;
    private final ModuleRegistry registry;
    private final DashboardViewModel viewModel;
    private final SamplingService sampling;

    /**
     * @param mock       demo data instead of real sensors
     * @param uiExecutor where snapshots are delivered ({@code Platform::runLater} in the app)
     */
    public AppContext(boolean mock, Executor uiExecutor) {
        this(mock, uiExecutor, AppPaths.fromEnvironment());
    }

    AppContext(boolean mock, Executor uiExecutor, AppPaths paths) {
        this.mock = mock;
        this.paths = paths;
        this.settings = new SettingsService(new SettingsRepository(paths.settingsFile()));
        this.lhm = new LhmBridge(paths);
        this.registry = new ModuleRegistry(List.of(
                new CpuModule(),
                new MemoryModule(),
                new DiskModule(),
                new NetworkModule(),
                new GpuModule(),
                new FpsModule(),
                new JvmModule()));

        Settings initial = settings.current();
        ProbeContext probeContext = new ProbeContext(mock, new SystemInfoHolder(), lhm, paths,
                () -> settings.current().intervalMs());
        List<ResourceProbe> probes = registry.modules().stream().map(m -> m.createProbe(probeContext)).toList();

        HistoryStore history = new HistoryStore(registry.allSeries(), initial.historyCapacity());
        this.viewModel = new DashboardViewModel(history, initial, settings::update);
        this.sampling = new SamplingService(probes,
                new CoalescingPublisher(uiExecutor, viewModel::onSnapshot), initial.intervalMs());

        // settings changes come from the drawer, on the FX thread
        settings.addListener(s -> {
            sampling.setInterval(s.intervalMs());
            viewModel.onSettings(s);
        });
        log.info("Monitor de Recursos {} · modo {} · configurações em {}",
                version(), mock ? "demonstração" : "real", paths.settingsFile());
    }

    /** Starts sampling (probes start on the sampler thread, never on the FX thread). */
    public void start() {
        sampling.start();
    }

    public boolean mock() {
        return mock;
    }

    public AppPaths paths() {
        return paths;
    }

    public ModuleRegistry registry() {
        return registry;
    }

    public DashboardViewModel viewModel() {
        return viewModel;
    }

    public ViewContext viewContext() {
        return new ViewContext(settings::current);
    }

    public static String version() {
        String v = AppContext.class.getPackage().getImplementationVersion();
        return v == null ? "dev" : v;
    }

    /** Stops sampling (closing probes and their child processes), the LHM bridge and flushes settings. */
    @Override
    public void close() {
        long start = System.nanoTime();
        sampling.close();
        lhm.close();
        settings.close();
        log.info("Encerrado em {} ms", (System.nanoTime() - start) / 1_000_000);
    }
}
