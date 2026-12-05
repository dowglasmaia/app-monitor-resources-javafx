package br.dev.dowglas.monitor.app;

import br.dev.dowglas.monitor.core.ui.Fonts;
import br.dev.dowglas.monitor.shell.DashboardView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * JavaFX lifecycle: services are built in {@link #init()} (off the FX thread), the window in
 * {@link #start(Stage)}, and everything is closed in {@link #stop()}.
 */
public final class MonitorApp extends Application {

    private static final Logger log = LoggerFactory.getLogger(MonitorApp.class);

    private AppContext context;

    @Override
    public void init() {
        long t0 = System.nanoTime();
        Fonts.load();
        context = new AppContext(isMock(getParameters().getRaw()), Platform::runLater);
        log.info("Serviços prontos em {} ms", (System.nanoTime() - t0) / 1_000_000);
    }

    @Override
    public void start(Stage stage) {
        DashboardView dashboard = new DashboardView(context.viewModel(), context.registry(), context.viewContext());
        AppWindow.show(stage, dashboard);
        context.start();
    }

    @Override
    public void stop() {
        if (context != null) {
            context.close();
        }
    }

    /** Demo mode: {@code --mock} / {@code mock} argument or {@code -Dmonitor.mock=true}. */
    static boolean isMock(List<String> args) {
        if (Boolean.getBoolean("monitor.mock")) {
            return true;
        }
        for (String arg : args) {
            if ("--mock".equalsIgnoreCase(arg) || "mock".equalsIgnoreCase(arg) || "--demo".equalsIgnoreCase(arg)) {
                return true;
            }
        }
        return false;
    }
}
