package br.dev.dowglas.monitor.app;

import javafx.application.Application;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point. Does not extend {@link Application} so the app starts from a plain classpath
 * (fat jar or jpackage image) without the JavaFX launcher module checks.
 *
 * <p>Monitor de Recursos — desenvolvido por Dowglas Maia, Engenheiro de Software.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Logger log = LoggerFactory.getLogger(Launcher.class);
        Thread.setDefaultUncaughtExceptionHandler((thread, e) ->
                log.error("Erro não tratado na thread {}", thread.getName(), e));
        Application.launch(MonitorApp.class, args);
    }
}
