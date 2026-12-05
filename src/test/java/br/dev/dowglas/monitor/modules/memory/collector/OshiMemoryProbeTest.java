package br.dev.dowglas.monitor.modules.memory.collector;

import br.dev.dowglas.monitor.modules.memory.domain.MemoryStatic;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OshiMemoryProbeTest {

    private final MemoryStatic base = new MemoryStatic(24e9, 2400, 3, 0, "DDR4", "");

    @Test
    void parsesSlotsAndFormFactorFromWmi() {
        MemoryStatic s = OshiMemoryProbe.parseSlots("4;8", base);
        assertThat(s.slotsTotal()).isEqualTo(4);
        assertThat(s.formFactor()).isEqualTo("DIMM");
        assertThat(OshiMemoryProbe.parseSlots("2;12", base).formFactor()).isEqualTo("SO-DIMM");
    }

    @Test
    void neverReportsFewerSlotsThanModulesAndToleratesGarbage() {
        assertThat(OshiMemoryProbe.parseSlots("1;8", base).slotsTotal()).isEqualTo(3);
        assertThat(OshiMemoryProbe.parseSlots("x;0", base).slotsTotal()).isEqualTo(3);
        assertThat(OshiMemoryProbe.parseSlots("", base)).isSameAs(base);
    }
}
