package br.dev.dowglas.monitor.modules.disk.collector;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OshiDiskProbeTest {

    @Test
    void normalizesWindowsMountsAndKeepsUnixOnes() {
        assertThat(OshiDiskProbe.normalize("C:\\")).isEqualTo("C:");
        assertThat(OshiDiskProbe.normalize(" g:\\ ")).isEqualTo("G:");
        assertThat(OshiDiskProbe.normalize("/home")).isEqualTo("/home");
    }
}
