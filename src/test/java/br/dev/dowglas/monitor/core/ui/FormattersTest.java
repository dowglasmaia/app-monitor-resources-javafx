package br.dev.dowglas.monitor.core.ui;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FormattersTest {

    private static final double GB = 1024d * 1024 * 1024;

    @Test
    void usesDecimalCommaAndDashForAbsent() {
        assertThat(Formatters.fixed(4.289, 2)).isEqualTo("4,29");
        assertThat(Formatters.fixed(-0.04, 1)).isEqualTo("0,0");
        assertThat(Formatters.fixed(-1.25, 1)).isEqualTo("-1,3");
        assertThat(Formatters.fixed(3.05, 2)).isEqualTo("3,05");
        assertThat(Formatters.integer(37.6)).isEqualTo("38");
        assertThat(Formatters.integer(Double.NaN)).isEqualTo("—");
        assertThat(Formatters.fixed(Double.POSITIVE_INFINITY, 1)).isEqualTo("—");
    }

    @Test
    void compactKeepsOneDecimalBelowTen() {
        assertThat(Formatters.compact(4)).isEqualTo("4,0");
        assertThat(Formatters.compact(16.4)).isEqualTo("16");
    }

    @Test
    void sizesAndRates() {
        assertThat(Formatters.bytes(4 * 1024 * 1024)).isEqualTo("4,0 MB");
        assertThat(Formatters.bytes(18.4 * GB)).isEqualTo("18 GB");
        assertThat(Formatters.usedOfTotalGb(18.4 * GB, 32 * GB)).isEqualTo("18,4 de 32 GB");
        assertThat(Formatters.usedOfTotal(310 * GB, 500 * GB)).isEqualTo("310 de 500 GB");
        assertThat(Formatters.usedOfTotal(1.6 * 1024 * GB, 4 * 1024 * GB)).isEqualTo("1,6 de 4,0 TB");
        assertThat(Formatters.megabitsPerSecond(5_250_000)).isEqualTo("42");
        assertThat(Formatters.megabytesPerSecond(84 * 1024 * 1024)).isEqualTo("84");
    }

    @Test
    void unitsAndDurations() {
        assertThat(Formatters.ghz(4.29e9)).isEqualTo("4,29");
        assertThat(Formatters.ghz(0)).isEqualTo("—");
        assertThat(Formatters.celsius(71.4)).isEqualTo("71 °C");
        assertThat(Formatters.watts(218.5)).isEqualTo("219 W");
        assertThat(Formatters.millis(14)).isEqualTo("14 ms");
        assertThat(Formatters.duration(45)).isEqualTo("45 s");
        assertThat(Formatters.duration(80)).isEqualTo("1 min 20 s");
        assertThat(Formatters.duration(7500)).isEqualTo("2 h 05 min");
        assertThat(Formatters.interval(500)).isEqualTo("500 ms");
        assertThat(Formatters.interval(1000)).isEqualTo("1 s");
        assertThat(Formatters.interval(1500)).isEqualTo("1,5 s");
    }
}
