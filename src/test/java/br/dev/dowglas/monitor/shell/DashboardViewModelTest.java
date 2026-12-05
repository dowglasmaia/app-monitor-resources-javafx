package br.dev.dowglas.monitor.shell;

import br.dev.dowglas.monitor.core.domain.AlertKind;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.module.HistorySeries;
import br.dev.dowglas.monitor.core.settings.Settings;
import br.dev.dowglas.monitor.core.ui.HistoryStore;
import br.dev.dowglas.monitor.testing.TestSample;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

import static org.assertj.core.api.Assertions.assertThat;

class DashboardViewModelTest {

    private final HistoryStore history = new HistoryStore(
            List.of(new HistorySeries("gpu", s -> s.percent(ResourceKind.GPU))), 10);
    private final List<UnaryOperator<Settings>> requested = new ArrayList<>();
    private final DashboardViewModel vm = new DashboardViewModel(history, Settings.DEFAULTS, requested::add);

    @Test
    void historyStartsWithTheCapacityFromSettings() {
        assertThat(history.capacity()).isEqualTo(300);
    }

    @Test
    void snapshotFeedsHistoryAlertsAndListeners() {
        List<Object> ticks = new ArrayList<>();
        vm.latestProperty().addListener((obs, old, s) -> ticks.add(s));
        vm.onSnapshot(TestSample.snapshot(1, TestSample.of(ResourceKind.GPU, 91)));

        assertThat(ticks).hasSize(1);
        assertThat(history.buffer("gpu").latest()).isEqualTo(91);
        assertThat(vm.alerts().isActive(AlertKind.GPU_USAGE)).isTrue();
        assertThat(vm.alerts().headline()).isEqualTo("GPU acima do limite");
    }

    @Test
    void alertPropertyChangesOnlyWhenTheStateChanges() {
        List<Object> changes = new ArrayList<>();
        vm.alertsProperty().addListener((obs, old, a) -> changes.add(a));
        vm.onSnapshot(TestSample.snapshot(1, TestSample.of(ResourceKind.GPU, 91)));
        vm.onSnapshot(TestSample.snapshot(2, TestSample.of(ResourceKind.GPU, 93)));
        vm.onSnapshot(TestSample.snapshot(3, TestSample.of(ResourceKind.GPU, 40)));
        assertThat(changes).hasSize(2);
        assertThat(vm.alerts().isEmpty()).isTrue();
    }

    @Test
    void selectingThePrimaryAlertJumpsToItsResource() {
        assertThat(vm.selected()).isEqualTo(ResourceKind.CPU);
        vm.selectPrimaryAlert();
        assertThat(vm.selected()).as("sem alerta, nada muda").isEqualTo(ResourceKind.CPU);
        vm.onSnapshot(TestSample.snapshot(1, TestSample.of(ResourceKind.GPU, 99)));
        vm.selectPrimaryAlert();
        assertThat(vm.selected()).isEqualTo(ResourceKind.GPU);
    }

    @Test
    void settingsChangeResizesHistoryKeepingRecentPoints() {
        for (int i = 1; i <= 20; i++) {
            vm.onSnapshot(TestSample.snapshot(i, TestSample.of(ResourceKind.GPU, i)));
        }
        Settings shorter = Settings.DEFAULTS.withInterval(5000).withHistoryMinutes(1);
        vm.onSettings(shorter);
        assertThat(history.capacity()).isEqualTo(12);
        assertThat(history.buffer("gpu").latest()).isEqualTo(20);
        assertThat(history.buffer("gpu").get(0)).isEqualTo(9);
        assertThat(vm.settings()).isEqualTo(shorter);
    }

    @Test
    void lowerLimitFromSettingsIsUsedOnTheNextTick() {
        vm.onSnapshot(TestSample.snapshot(1, TestSample.of(ResourceKind.GPU, 70)));
        assertThat(vm.alerts().isEmpty()).isTrue();
        vm.onSettings(Settings.DEFAULTS.withLimit(AlertKind.GPU_USAGE, 60));
        vm.onSnapshot(TestSample.snapshot(2, TestSample.of(ResourceKind.GPU, 70)));
        assertThat(vm.alerts().isActive(AlertKind.GPU_USAGE)).isTrue();
    }

    @Test
    void settingsRequestsGoToTheService() {
        vm.updateSettings(s -> s.withInterval(2000));
        assertThat(requested).hasSize(1);
        assertThat(requested.get(0).apply(Settings.DEFAULTS).intervalMs()).isEqualTo(2000);
    }
}
