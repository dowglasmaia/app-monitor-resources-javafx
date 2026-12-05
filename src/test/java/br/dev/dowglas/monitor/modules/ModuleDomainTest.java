package br.dev.dowglas.monitor.modules;

import br.dev.dowglas.monitor.modules.cpu.domain.CpuNames;
import br.dev.dowglas.monitor.modules.cpu.domain.CpuSample;
import br.dev.dowglas.monitor.modules.cpu.domain.CpuStatic;
import br.dev.dowglas.monitor.modules.disk.domain.DiskRates;
import br.dev.dowglas.monitor.modules.memory.domain.MemorySample;
import br.dev.dowglas.monitor.modules.memory.domain.MemoryStatic;
import br.dev.dowglas.monitor.modules.network.domain.NetworkSample;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Pure rules of the resource modules (no hardware access). */
class ModuleDomainTest {

    private static final double GB = 1024d * 1024 * 1024;

    @Test
    void cpuNames() {
        assertThat(CpuNames.clean("AMD Ryzen 7 5700G with Radeon Graphics         ")).isEqualTo("AMD Ryzen 7 5700G");
        assertThat(CpuNames.clean("Intel(R) Core(TM) i7-9700K CPU @ 3.60GHz")).isEqualTo("Intel Core i7-9700K");
        assertThat(CpuNames.clean("AMD Ryzen 9 5950X 16-Core Processor")).isEqualTo("AMD Ryzen 9 5950X");
        assertThat(CpuNames.clean("  ")).isEqualTo("Processador");
    }

    @Test
    void cpuPeakLoadIsTheBusiestThread() {
        CpuSample s = new CpuSample(40, new double[] {10, 97, Double.NaN, 30}, 4.29e9, Double.NaN, Double.NaN, CpuStatic.UNKNOWN);
        assertThat(s.percent()).isEqualTo(40);
        assertThat(s.peakLoad()).isEqualTo(97);
    }

    @Test
    void memoryBreakdownAndReservedHardware() {
        MemoryStatic info = new MemoryStatic(24 * GB, 2400, 3, 4, "DDR4", "DIMM");
        MemorySample s = MemorySample.of(23.8 * GB, 5 * GB, 3 * GB, info);
        assertThat(s.usedBytes()).isEqualTo(18.8 * GB);
        assertThat(s.cachedBytes()).isEqualTo(3 * GB);
        assertThat(s.freeBytes()).isEqualTo(2 * GB);
        assertThat(s.percent()).isCloseTo(79.0, org.assertj.core.api.Assertions.within(0.1));
        assertThat(s.reservedBytes()).isCloseTo(0.2 * GB, org.assertj.core.api.Assertions.within(1.0));

        MemorySample unknownCache = MemorySample.of(16 * GB, 8 * GB, Double.NaN, info);
        assertThat(unknownCache.cachedBytes()).isNaN();
        assertThat(unknownCache.freeBytes()).isEqualTo(8 * GB);
    }

    @Test
    void diskRates() {
        assertThat(DiskRates.activePercent(1000, 1500, 1000)).isEqualTo(50);
        assertThat(DiskRates.activePercent(1000, 3000, 1000)).as("limitado a 100").isEqualTo(100);
        assertThat(DiskRates.activePercent(5000, 10, 1000)).as("contador reiniciado").isNaN();
        assertThat(DiskRates.perSecond(0, 2_000_000, 500)).isEqualTo(4_000_000);
        assertThat(DiskRates.cleanModel("KINGSTON SKC3000S1024G (Standard disk drives)")).isEqualTo("KINGSTON SKC3000S1024G");
        assertThat(DiskRates.cleanModel(null)).isEmpty();
    }

    @Test
    void networkLabels() {
        assertThat(NetworkSample.linkLabel(2.5e9)).isEqualTo("Link de 2,5 Gb/s");
        assertThat(NetworkSample.linkLabel(1e9)).isEqualTo("Link de 1 Gb/s");
        assertThat(NetworkSample.linkLabel(100e6)).isEqualTo("Link de 100 Mb/s");
        assertThat(NetworkSample.linkLabel(0)).isEmpty();
        assertThat(NetworkSample.toMegabits(5_250_000)).isEqualTo(42);
        assertThat(new NetworkSample("eth", 1e9, 1, 1, 10).percent()).as("rede não entra no donut").isNaN();
    }
}
