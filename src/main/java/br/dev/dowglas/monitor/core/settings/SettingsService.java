package br.dev.dowglas.monitor.core.settings;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * Holds the current {@link Settings}, notifies listeners on the caller thread and saves to disk
 * with a debounce on a dedicated I/O thread (never on the FX thread).
 */
public final class SettingsService implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(SettingsService.class);
    public static final long SAVE_DEBOUNCE_MS = 400;

    private final SettingsRepository repository;
    private final ScheduledExecutorService io;
    private final List<Consumer<Settings>> listeners = new CopyOnWriteArrayList<>();
    private volatile Settings current;
    private ScheduledFuture<?> pendingSave;

    public SettingsService(SettingsRepository repository) {
        this.repository = repository;
        this.current = repository.load();
        this.io = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "monitor-settings-io");
            t.setDaemon(true);
            return t;
        });
    }

    public Settings current() {
        return current;
    }

    public void addListener(Consumer<Settings> listener) {
        listeners.add(listener);
    }

    /** Applies a change, notifies listeners (only if something changed) and schedules a save. */
    public void update(UnaryOperator<Settings> change) {
        Settings next;
        synchronized (this) {
            next = change.apply(current).sanitized();
            if (next.equals(current)) {
                return;
            }
            current = next;
            if (pendingSave != null) {
                pendingSave.cancel(false);
            }
            pendingSave = io.schedule(this::saveNow, SAVE_DEBOUNCE_MS, TimeUnit.MILLISECONDS);
        }
        for (Consumer<Settings> listener : listeners) {
            listener.accept(next);
        }
    }

    private void saveNow() {
        try {
            repository.save(current);
        } catch (IOException e) {
            log.warn("Falha ao salvar configurações em {}: {}", repository.file(), e.getMessage());
        }
    }

    /** Flushes a pending save and stops the I/O thread. */
    @Override
    public void close() {
        boolean flush;
        synchronized (this) {
            flush = pendingSave != null && pendingSave.cancel(false);
        }
        io.shutdown();
        if (flush) {
            saveNow();
        }
        try {
            io.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
