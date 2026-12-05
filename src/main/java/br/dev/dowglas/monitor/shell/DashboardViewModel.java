package br.dev.dowglas.monitor.shell;

import br.dev.dowglas.monitor.core.domain.AlertEvaluator;
import br.dev.dowglas.monitor.core.domain.AlertState;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.Snapshot;
import br.dev.dowglas.monitor.core.settings.Settings;
import br.dev.dowglas.monitor.core.ui.HistoryStore;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * Dashboard state, owned by the FX thread: latest snapshot, alerts, selected resource, settings
 * and drawer visibility. No collection logic here; snapshots arrive from the sampler through
 * {@link #onSnapshot(Snapshot)} (already on the FX thread).
 */
public final class DashboardViewModel {

    private final HistoryStore history;
    private final AlertEvaluator evaluator = new AlertEvaluator();
    private final Consumer<UnaryOperator<Settings>> settingsUpdater;

    private final ReadOnlyObjectWrapper<Snapshot> latest = new ReadOnlyObjectWrapper<>(this, "latest");
    private final ReadOnlyObjectWrapper<AlertState> alerts = new ReadOnlyObjectWrapper<>(this, "alerts", AlertState.NONE);
    private final ReadOnlyObjectWrapper<Settings> settings = new ReadOnlyObjectWrapper<>(this, "settings");
    private final ObjectProperty<ResourceKind> selected = new SimpleObjectProperty<>(this, "selected", ResourceKind.CPU);
    private final BooleanProperty drawerOpen = new SimpleBooleanProperty(this, "drawerOpen");

    public DashboardViewModel(HistoryStore history, Settings initial, Consumer<UnaryOperator<Settings>> settingsUpdater) {
        this.history = history;
        this.settingsUpdater = settingsUpdater;
        this.settings.set(initial);
        history.resize(initial.historyCapacity());
    }

    /** New tick: record history, evaluate alerts, then publish the snapshot (listeners redraw). */
    public void onSnapshot(Snapshot snapshot) {
        history.append(snapshot);
        AlertState next = evaluator.evaluate(snapshot, settings.get().limits());
        if (!next.equals(alerts.get())) {
            alerts.set(next);
        }
        latest.set(snapshot);
    }

    /** Settings changed (drawer or file): resize history, keeping the most recent points. */
    public void onSettings(Settings next) {
        history.resize(next.historyCapacity());
        settings.set(next);
    }

    /** Requests a settings change; the settings service persists it and calls {@link #onSettings}. */
    public void updateSettings(UnaryOperator<Settings> change) {
        settingsUpdater.accept(change);
    }

    /** Selects the resource of the most important alert (header badge, donut "Ver detalhes"). */
    public void selectPrimaryAlert() {
        AlertState state = alerts.get();
        if (state.primary() != null) {
            selected.set(state.primary().resource());
        }
    }

    public HistoryStore history() {
        return history;
    }

    public ReadOnlyObjectProperty<Snapshot> latestProperty() {
        return latest.getReadOnlyProperty();
    }

    public Snapshot latest() {
        return latest.get();
    }

    public ReadOnlyObjectProperty<AlertState> alertsProperty() {
        return alerts.getReadOnlyProperty();
    }

    public AlertState alerts() {
        return alerts.get();
    }

    public ReadOnlyObjectProperty<Settings> settingsProperty() {
        return settings.getReadOnlyProperty();
    }

    public Settings settings() {
        return settings.get();
    }

    public ObjectProperty<ResourceKind> selectedProperty() {
        return selected;
    }

    public ResourceKind selected() {
        return selected.get();
    }

    public BooleanProperty drawerOpenProperty() {
        return drawerOpen;
    }
}
