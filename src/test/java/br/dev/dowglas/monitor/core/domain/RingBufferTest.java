package br.dev.dowglas.monitor.core.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RingBufferTest {

    @Test
    void keepsTheMostRecentValuesOldestFirst() {
        RingBuffer b = new RingBuffer(3);
        for (int i = 1; i <= 5; i++) {
            b.add(i);
        }
        assertThat(b.size()).isEqualTo(3);
        assertThat(new double[] {b.get(0), b.get(1), b.get(2)}).containsExactly(3, 4, 5);
        assertThat(b.latest()).isEqualTo(5);
    }

    @Test
    void maxIgnoresAbsentValues() {
        RingBuffer b = new RingBuffer(4);
        b.add(Double.NaN);
        b.add(7);
        b.add(Double.NaN);
        b.add(3);
        assertThat(b.max()).isEqualTo(7);
        assertThat(new RingBuffer(2).max()).isNaN();
    }

    @Test
    void resizeKeepsTheNewestPoints() {
        RingBuffer b = new RingBuffer(5);
        for (int i = 1; i <= 5; i++) {
            b.add(i);
        }
        b.resize(2);
        assertThat(b.capacity()).isEqualTo(2);
        assertThat(new double[] {b.get(0), b.get(1)}).containsExactly(4, 5);

        b.resize(4);
        b.add(6);
        assertThat(b.size()).isEqualTo(3);
        assertThat(new double[] {b.get(0), b.get(1), b.get(2)}).containsExactly(4, 5, 6);
    }

    @Test
    void indexOutsideTheDataFails() {
        RingBuffer b = new RingBuffer(2);
        b.add(1);
        assertThatThrownBy(() -> b.get(1)).isInstanceOf(IndexOutOfBoundsException.class);
    }

    @Test
    void capacityFollowsHistoryAndInterval() {
        assertThat(RingBuffer.capacityFor(5, 1000)).isEqualTo(300);
        assertThat(RingBuffer.capacityFor(5, 500)).isEqualTo(600);
        assertThat(RingBuffer.capacityFor(1, 5000)).isEqualTo(12);
        assertThatThrownBy(() -> RingBuffer.capacityFor(0, 5000)).isInstanceOf(IllegalArgumentException.class);
    }
}
