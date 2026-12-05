package br.dev.dowglas.monitor.core.domain;

import br.dev.dowglas.monitor.testing.TestSample;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AlertEvaluatorTest {

    private final AlertEvaluator evaluator = new AlertEvaluator();
    private final AlertLimits limits = AlertLimits.DEFAULTS;

    private AlertState gpu(double usage) {
        return evaluator.evaluate(TestSample.snapshot(0, TestSample.of(ResourceKind.GPU, usage)), limits);
    }

    @Test
    void startsAboveTheLimitAndClearsOnlyBelowTheHysteresis() {
        assertThat(gpu(84).isEmpty()).isTrue();
        assertThat(gpu(86).isActive(AlertKind.GPU_USAGE)).isTrue();
        assertThat(gpu(83).isActive(AlertKind.GPU_USAGE)).as("dentro da histerese").isTrue();
        assertThat(gpu(81.9).isEmpty()).isTrue();
    }

    @Test
    void temperatureRuleUsesTheTemperatureLimit() {
        Snapshot hot = TestSample.snapshot(0, new TestSample(ResourceKind.GPU, 40, 82));
        AlertState state = evaluator.evaluate(hot, limits);
        assertThat(state.active()).containsExactly(AlertKind.GPU_TEMPERATURE);
        assertThat(state.headline()).isEqualTo("GPU acima da temperatura");
        assertThat(state.isAlert(ResourceKind.GPU)).isTrue();
    }

    @Test
    void absentValuesNeverAlertAndClearPreviousAlerts() {
        assertThat(gpu(95).count()).isEqualTo(1);
        assertThat(gpu(Double.NaN).isEmpty()).isTrue();
    }

    @Test
    void severalAlertsAreSummarizedAndOrderedByPriority() {
        Snapshot snap = TestSample.snapshot(0,
                TestSample.of(ResourceKind.CPU, 99),
                TestSample.of(ResourceKind.MEMORY, 99),
                TestSample.of(ResourceKind.GPU, 99));
        AlertState state = evaluator.evaluate(snap, limits);
        assertThat(state.count()).isEqualTo(3);
        assertThat(state.primary()).isEqualTo(AlertKind.GPU_USAGE);
        assertThat(state.headline()).isEqualTo("3 recursos acima do limite");
    }

    @Test
    void lowerLimitTriggersImmediately() {
        Snapshot snap = TestSample.snapshot(0, TestSample.of(ResourceKind.CPU, 50));
        assertThat(evaluator.evaluate(snap, limits).isEmpty()).isTrue();
        assertThat(evaluator.evaluate(snap, limits.with(AlertKind.CPU_USAGE, 40)).isActive(AlertKind.CPU_USAGE)).isTrue();
    }
}
