package br.dev.dowglas.monitor.core.ui;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.module.HistorySeries;
import br.dev.dowglas.monitor.testing.TestSample;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HistoryStoreTest {

    private final HistoryStore store = new HistoryStore(List.of(
            new HistorySeries("cpu", s -> s.percent(ResourceKind.CPU)),
            new HistorySeries("gpu", s -> s.percent(ResourceKind.GPU))), 3);

    @Test
    void appendsOnePointPerSeriesWithGapsForAbsentValues() {
        store.append(TestSample.snapshot(0, TestSample.of(ResourceKind.CPU, 10)));
        store.append(TestSample.snapshot(1, TestSample.of(ResourceKind.CPU, 20), TestSample.of(ResourceKind.GPU, 70)));
        assertThat(store.buffer("cpu").latest()).isEqualTo(20);
        assertThat(store.buffer("gpu").get(0)).isNaN();
        assertThat(store.buffer("gpu").latest()).isEqualTo(70);
    }

    @Test
    void resizeKeepsRecentPointsInEverySeries() {
        for (int i = 1; i <= 3; i++) {
            store.append(TestSample.snapshot(i, TestSample.of(ResourceKind.CPU, i)));
        }
        store.resize(2);
        assertThat(store.capacity()).isEqualTo(2);
        assertThat(store.buffer("cpu").get(0)).isEqualTo(2);
        assertThat(store.buffer("gpu").capacity()).isEqualTo(2);
    }

    @Test
    void unknownSeriesIsAWiringError() {
        assertThatThrownBy(() -> store.buffer("disk")).isInstanceOf(IllegalArgumentException.class);
    }
}
