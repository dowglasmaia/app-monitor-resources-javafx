package br.dev.dowglas.monitor.shell;

import br.dev.dowglas.monitor.core.domain.AlertKind;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.settings.Settings;
import br.dev.dowglas.monitor.core.ui.Formatters;
import br.dev.dowglas.monitor.core.ui.Icons;
import br.dev.dowglas.monitor.core.ui.Theme;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Pos;
import javafx.scene.CacheHint;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Settings panel sliding in from the right over a dark veil (220 ms). Closes with Esc, the close
 * button or a click on the veil. Every change goes straight to the settings service, which
 * notifies the dashboard and saves with a debounce.
 */
final class SettingsDrawer extends StackPane {

    static final double WIDTH = 420;
    static final Duration TRANSITION = Duration.millis(220);

    private static final List<AlertKind> ALERT_ORDER = List.of(
            AlertKind.CPU_USAGE, AlertKind.MEMORY_USAGE, AlertKind.DISK_ACTIVE,
            AlertKind.GPU_USAGE, AlertKind.GPU_TEMPERATURE);

    private final DashboardViewModel vm;
    private final Region veil = new Region();
    private final VBox panel = new VBox(18);
    private final ToggleGroup intervals = new ToggleGroup();
    private final Slider history = new Slider(Settings.MIN_HISTORY_MINUTES, Settings.MAX_HISTORY_MINUTES, 5);
    private final Label historyValue = new Label();
    private final Label historyHint = new Label();
    private final Map<AlertKind, Slider> limitSliders = new EnumMap<>(AlertKind.class);
    private final Map<AlertKind, Label> limitValues = new EnumMap<>(AlertKind.class);
    private ParallelTransition running;
    private boolean syncing;

    SettingsDrawer(DashboardViewModel vm) {
        this.vm = vm;
        veil.getStyleClass().add("drawer-veil");
        veil.setOnMouseClicked(e -> vm.drawerOpenProperty().set(false));

        panel.getStyleClass().add("drawer");
        panel.setMinWidth(WIDTH);
        panel.setPrefWidth(WIDTH);
        panel.setMaxWidth(WIDTH);
        panel.setOnMouseClicked(e -> e.consume());

        Label title = new Label("Configurações");
        title.getStyleClass().add("drawer-title");
        Button close = new Button();
        close.getStyleClass().add("ghost-button");
        close.setGraphic(Icons.icon("M6 6l12 12 M18 6L6 18", Theme.TEXT, 14));
        close.setAccessibleText("Fechar configurações");
        close.setOnAction(e -> vm.drawerOpenProperty().set(false));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox head = new HBox(title, spacer, close);
        head.setAlignment(Pos.CENTER_LEFT);

        VBox sections = new VBox(14, intervalSection(), historySection(), alertSection());
        ScrollPane scroll = new ScrollPane(sections);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        Label saved = new Label("Salvo automaticamente em ~/.monitor-recursos/settings.json");
        saved.getStyleClass().add("drawer-hint");
        saved.setWrapText(true);

        panel.getChildren().addAll(head, scroll, saved);
        StackPane.setAlignment(panel, Pos.CENTER_RIGHT);
        getChildren().addAll(veil, panel);

        setVisible(false);
        panel.setTranslateX(WIDTH);
        veil.setOpacity(0);
        vm.settingsProperty().addListener((obs, old, s) -> sync(s));
        vm.drawerOpenProperty().addListener((obs, was, open) -> animate(open));
        sync(vm.settings());
    }

    private VBox intervalSection() {
        HBox segmented = new HBox();
        segmented.getStyleClass().add("segmented");
        for (int ms : Settings.INTERVALS_MS) {
            ToggleButton b = new ToggleButton(Formatters.interval(ms));
            b.setUserData(ms);
            b.setToggleGroup(intervals);
            b.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(b, Priority.ALWAYS);
            segmented.getChildren().add(b);
        }
        intervals.selectedToggleProperty().addListener((obs, old, sel) -> {
            if (sel == null) {
                old.setSelected(true); // keep one selected
                return;
            }
            if (!syncing) {
                int ms = (Integer) sel.getUserData();
                vm.updateSettings(s -> s.withInterval(ms));
            }
        });
        Label hint = new Label("Intervalos menores deixam os gráficos mais suaves e usam um pouco mais de CPU.");
        hint.getStyleClass().add("drawer-hint");
        hint.setWrapText(true);
        return section("Atualização", label("Intervalo de atualização"), segmented, hint);
    }

    private VBox historySection() {
        history.setMajorTickUnit(1);
        history.setMinorTickCount(0);
        history.setSnapToTicks(true);
        history.setBlockIncrement(1);
        history.getStyleClass().add("slider-cpu");
        history.valueProperty().addListener((obs, old, v) -> {
            int minutes = (int) Math.round(v.doubleValue());
            historyValue.setText(minutes + " min");
            if (!syncing) {
                vm.updateSettings(s -> s.withHistoryMinutes(minutes));
            }
        });
        historyValue.getStyleClass().add("drawer-value");
        historyHint.getStyleClass().add("drawer-hint");
        return section("Histórico", row(label("Histórico dos gráficos"), historyValue), history, historyHint);
    }

    private VBox alertSection() {
        VBox rows = new VBox(14);
        for (AlertKind kind : ALERT_ORDER) {
            Slider slider = new Slider(kind.min(), kind.max(), kind.min());
            slider.setBlockIncrement(1);
            slider.getStyleClass().add(sliderClass(kind.resource()));
            slider.setAccessibleText(alertTitle(kind));
            Label value = new Label();
            value.getStyleClass().add("drawer-value");
            String unit = kind.isTemperature() ? " °C" : "%";
            slider.valueProperty().addListener((obs, old, v) -> {
                int limit = (int) Math.round(v.doubleValue());
                value.setText(limit + unit);
                if (!syncing) {
                    vm.updateSettings(s -> s.withLimit(kind, limit));
                }
            });
            limitSliders.put(kind, slider);
            limitValues.put(kind, value);
            rows.getChildren().add(new VBox(8, row(label(alertTitle(kind)), value), slider));
        }
        Label hint = new Label("Um alerta acende acima do limite e apaga 3 pontos abaixo dele.");
        hint.getStyleClass().add("drawer-hint");
        hint.setWrapText(true);
        return section("Alertas", rows, hint);
    }

    private static String alertTitle(AlertKind kind) {
        return switch (kind) {
            case CPU_USAGE -> "CPU · uso";
            case MEMORY_USAGE -> "Memória · uso";
            case DISK_ACTIVE -> "Disco · tempo ativo";
            case GPU_USAGE -> "GPU · uso";
            case GPU_TEMPERATURE -> "GPU · temperatura";
        };
    }

    private static String sliderClass(ResourceKind kind) {
        return switch (kind) {
            case MEMORY -> "slider-mem";
            case DISK -> "slider-disk";
            case GPU -> "slider-gpu";
            default -> "slider-cpu";
        };
    }

    /** Reflects settings into the controls without writing them back. */
    private void sync(Settings s) {
        syncing = true;
        try {
            intervals.getToggles().stream()
                    .filter(t -> (Integer) t.getUserData() == s.intervalMs())
                    .findFirst()
                    .ifPresent(t -> t.setSelected(true));
            history.setValue(s.historyMinutes());
            historyValue.setText(s.historyMinutes() + " min");
            historyHint.setText(s.historyCapacity() + " pontos por gráfico");
            for (AlertKind kind : ALERT_ORDER) {
                double limit = s.limits().limitFor(kind);
                limitSliders.get(kind).setValue(limit);
                limitValues.get(kind).setText(Formatters.integer(limit) + (kind.isTemperature() ? " °C" : "%"));
            }
        } finally {
            syncing = false;
        }
    }

    private void animate(boolean open) {
        if (running != null) {
            running.stop();
        }
        setVisible(true);
        panel.setCache(true);
        panel.setCacheHint(CacheHint.SPEED);
        TranslateTransition slide = new TranslateTransition(TRANSITION, panel);
        slide.setToX(open ? 0 : WIDTH);
        slide.setInterpolator(open ? Interpolator.EASE_OUT : Interpolator.EASE_IN);
        FadeTransition fade = new FadeTransition(TRANSITION, veil);
        fade.setToValue(open ? 1 : 0);
        running = new ParallelTransition(slide, fade);
        running.setOnFinished(e -> {
            panel.setCache(false);
            running = null;
            if (!open) {
                setVisible(false);
            } else {
                panel.requestFocus();
            }
        });
        running.play();
    }

    private static VBox section(String title, javafx.scene.Node... children) {
        Label t = new Label(title.toUpperCase(java.util.Locale.ROOT));
        t.getStyleClass().add("drawer-section-title");
        VBox box = new VBox(12, t);
        box.getChildren().addAll(children);
        box.getStyleClass().add("drawer-section");
        return box;
    }

    private static Label label(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("drawer-label");
        return l;
    }

    private static HBox row(Label left, Label right) {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox box = new HBox(left, spacer, right);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }
}
