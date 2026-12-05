package br.dev.dowglas.monitor.shell;

import br.dev.dowglas.monitor.core.domain.AlertState;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.Snapshot;
import br.dev.dowglas.monitor.core.module.ModuleRegistry;
import br.dev.dowglas.monitor.core.module.ResourceModule;
import br.dev.dowglas.monitor.core.module.ResourceView;
import br.dev.dowglas.monitor.core.module.ViewContext;
import br.dev.dowglas.monitor.core.settings.Settings;
import javafx.scene.Node;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The single "Visão geral" screen: header, ring + line chart, six resource cards, the selected
 * resource's detail and the footer, with the settings drawer on top. Layout is sized for a fixed
 * 1440×960 scene. Every tick does one pass of cheap text updates and at most two canvas redraws.
 */
public final class DashboardView extends StackPane {

    public static final double WIDTH = 1440;
    public static final double HEIGHT = 960;

    private static final Logger log = LoggerFactory.getLogger(DashboardView.class);

    private final DashboardViewModel vm;
    private final Map<ResourceKind, ResourceView> views = new EnumMap<>(ResourceKind.class);
    private final List<ResourceCard> cards = new ArrayList<>();
    private final List<ResourceView> footerViews = new ArrayList<>();
    private final DonutCard donut;
    private final ChartCard chart = new ChartCard();
    private final DetailHost detail = new DetailHost();
    private final SettingsDrawer drawer;
    private boolean suspended;
    private long lastWarnMillis;

    public DashboardView(DashboardViewModel vm, ModuleRegistry registry, ViewContext context) {
        this.vm = vm;
        getStyleClass().add("app-root");
        donut = new DonutCard(vm);

        HBox cardRow = new HBox(12);
        for (ResourceModule module : registry.cards()) {
            ResourceView view = module.createView(context);
            views.put(module.kind(), view);
            ResourceCard card = new ResourceCard(module.kind(), view.cardContent(),
                    () -> vm.selectedProperty().set(module.kind()));
            card.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(card, Priority.ALWAYS);
            card.setPrefWidth(1);
            cards.add(card);
            cardRow.getChildren().add(card);
        }
        cardRow.setMinHeight(130);
        cardRow.setPrefHeight(130);

        List<Node> footerNodes = new ArrayList<>();
        for (ResourceModule module : registry.footer()) {
            ResourceView view = module.createView(context);
            footerViews.add(view);
            footerNodes.add(view.cardContent());
        }

        donut.setMinWidth(520);
        donut.setPrefWidth(520);
        HBox.setHgrow(chart, Priority.ALWAYS);
        HBox overview = new HBox(16, donut, chart);
        overview.setMinHeight(326);
        overview.setPrefHeight(326);

        VBox.setVgrow(detail, Priority.ALWAYS);
        detail.setMinHeight(200);

        VBox content = new VBox(16, new HeaderBar(vm), overview, cardRow, detail, new FooterCredit(footerNodes));
        content.getStyleClass().add("content");

        drawer = new SettingsDrawer(vm);
        getChildren().addAll(content, drawer);

        addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE && vm.drawerOpenProperty().get()) {
                vm.drawerOpenProperty().set(false);
                e.consume();
            }
        });
        vm.selectedProperty().addListener((obs, old, kind) -> select(kind));
        vm.latestProperty().addListener((obs, old, snap) -> refresh(snap));
        vm.settingsProperty().addListener((obs, old, s) -> refresh(vm.latest()));
        select(vm.selected());
    }

    /** Pauses drawing while the window is minimized; data keeps flowing into history and alerts. */
    public void setSuspended(boolean value) {
        if (suspended == value) {
            return;
        }
        suspended = value;
        donut.canvas().setDrawSuspended(value);
        chart.canvas().setDrawSuspended(value);
        if (!value) {
            refresh(vm.latest());
        }
    }

    /** Turns transitions off (used by the snapshot test for deterministic captures). */
    public void setAnimationsEnabled(boolean enabled) {
        detail.setAnimate(enabled);
    }

    private void select(ResourceKind kind) {
        ResourceView view = views.get(kind);
        if (view == null) {
            return;
        }
        for (ResourceCard card : cards) {
            card.setSelected(card.kind() == kind);
        }
        chart.select(kind, view.chart(), vm.settings());
        detail.show(view.detail());
        refresh(vm.latest());
    }

    private void refresh(Snapshot snap) {
        if (snap == null || suspended) {
            return;
        }
        AlertState alerts = vm.alerts();
        Settings settings = vm.settings();
        try {
            for (ResourceCard card : cards) {
                views.get(card.kind()).updateCard(snap, alerts, settings);
                card.setAlert(alerts.isAlert(card.kind()));
            }
            ResourceView selected = views.get(vm.selected());
            if (selected != null) {
                selected.updateDetail(snap, alerts, settings);
            }
            for (ResourceView footer : footerViews) {
                footer.updateCard(snap, alerts, settings);
            }
            donut.update(snap, alerts, settings);
            chart.update(snap, vm.history(), settings);
        } catch (RuntimeException e) {
            // a broken view must not stop the next tick; log at most once a minute
            long now = System.currentTimeMillis();
            if (now - lastWarnMillis > 60_000) {
                lastWarnMillis = now;
                log.warn("Falha ao atualizar a tela: {}", e.toString(), e);
            }
        }
    }
}
