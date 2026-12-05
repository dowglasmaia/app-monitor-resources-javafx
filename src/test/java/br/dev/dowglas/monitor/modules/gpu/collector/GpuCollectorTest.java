package br.dev.dowglas.monitor.modules.gpu.collector;

import br.dev.dowglas.monitor.core.platform.lhm.LhmFrame;
import br.dev.dowglas.monitor.core.platform.lhm.LhmParser;
import br.dev.dowglas.monitor.core.platform.lhm.LhmReading;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuReading;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuStatic;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class GpuCollectorTest {

    private static final double MIB = 1024d * 1024;

    private static LhmFrame fixture() throws Exception {
        try (InputStream in = GpuCollectorTest.class.getResourceAsStream("/lhm/amd-frame.json")) {
            return new LhmParser().parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @Test
    void lhmFrameFromThisMachineMapsAmdGpuSensors() throws Exception {
        LhmFrame frame = fixture();
        assertThat(frame.admin()).isFalse();
        assertThat(frame.hardwareNames("Gpu")).containsExactly("AMD Radeon RX 6600");

        GpuReading r = LhmGpuProvider.fromFrame(frame, "");
        assertThat(r.usagePercent()).isCloseTo(0.255, within(1e-9));
        assertThat(r.vramUsedBytes()).isEqualTo(2503 * MIB);
        assertThat(r.vramTotalBytes()).isEqualTo(8176 * MIB);
        assertThat(r.temperatureC()).isEqualTo(36);
        assertThat(r.powerW()).isEqualTo(15);
    }

    @Test
    void cpuSensorsWithoutAdminReportZeroAndAreFound() throws Exception {
        LhmFrame frame = fixture();
        assertThat(frame.find("Cpu", "Temperature", "Tctl")).isZero(); // treated as absent by the CPU probe
        assertThat(frame.find("Cpu", "Temperature", "nope")).isNaN();
    }

    @Test
    void picksThePreferredGpuThenADiscreteOne() {
        LhmFrame frame = new LhmFrame(0, false, List.of(
                new LhmReading("GpuIntel", "Intel UHD 770", "Load", "D3D 3D", 5),
                new LhmReading("GpuNvidia", "NVIDIA GeForce RTX 3070", "Load", "GPU Core", 91),
                new LhmReading("GpuNvidia", "NVIDIA GeForce RTX 3070", "Temperature", "GPU Core", 71)));
        assertThat(LhmGpuProvider.pickGpu(frame, "")).isEqualTo("NVIDIA GeForce RTX 3070");
        assertThat(LhmGpuProvider.pickGpu(frame, "Intel UHD 770")).isEqualTo("Intel UHD 770");
        assertThat(LhmGpuProvider.fromFrame(frame, "").usagePercent()).isEqualTo(91);
        assertThat(LhmGpuProvider.fromFrame(new LhmFrame(0, false, List.of()), "")).isEqualTo(GpuReading.EMPTY);
    }

    @Test
    void parsesNvidiaSmiCsv() {
        GpuReading r = NvidiaSmiGpuProvider.parse("45, 5800, 8192, 71, 218.50");
        assertThat(r.usagePercent()).isEqualTo(45);
        assertThat(r.vramUsedBytes()).isEqualTo(5800 * MIB);
        assertThat(r.vramTotalBytes()).isEqualTo(8192 * MIB);
        assertThat(r.temperatureC()).isEqualTo(71);
        assertThat(r.powerW()).isEqualTo(218.5);

        GpuReading na = NvidiaSmiGpuProvider.parse("12, 300, 4096, [N/A], [N/A]");
        assertThat(na.temperatureC()).isNaN();
        assertThat(na.powerW()).isNaN();
        assertThat(NvidiaSmiGpuProvider.parse("garbage")).isNull();
    }

    @Test
    void parsesTypeperfStream() {
        TypeperfGpuParser parser = new TypeperfGpuParser();
        assertThat(parser.accept("")).isNull();
        assertThat(parser.accept("\"(PDH-CSV 4.0)\",\"\\\\PC\\GPU Engine(pid_1_luid_0x0_phys_0_eng_0_engtype_3D)\\Utilization Percentage\","
                + "\"\\\\PC\\GPU Engine(pid_2_luid_0x0_phys_0_eng_0_engtype_3D)\\Utilization Percentage\","
                + "\"\\\\PC\\GPU Adapter Memory(luid_0x0_phys_0)\\Dedicated Usage\"")).isNull();
        GpuReading r = parser.accept("\"12/05/2026 17:00:00.000\",\"30.5\",\"12.0\",\"2147483648\"");
        assertThat(r.usagePercent()).isEqualTo(42.5);
        assertThat(r.vramUsedBytes()).isEqualTo(2147483648d);
        assertThat(parser.accept("\"12/05/2026 17:00:01.000\",\"80\",\"70\",\" \"").usagePercent()).isEqualTo(100);
    }

    @Test
    void compositeMergesByPriorityAndFallsBackWhenTheFirstSourceIsSilent() {
        AtomicLong clock = new AtomicLong();
        FakeProvider lhm = new FakeProvider("LHM", new GpuReading(Double.NaN, 1e9, 8e9, 60, Double.NaN));
        FakeProvider smi = new FakeProvider("nvidia-smi", new GpuReading(55, 2e9, 8e9, 70, 150));
        CompositeGpuProvider composite = new CompositeGpuProvider(List.of(lhm, smi), clock::get);
        composite.start();
        assertThat(composite.startedCount()).isEqualTo(1);

        GpuReading first = composite.read();
        assertThat(first.temperatureC()).isEqualTo(60);
        assertThat(composite.startedCount()).as("LHM tem dados: não inicia o próximo").isEqualTo(1);

        lhm.reading = GpuReading.EMPTY;
        clock.addAndGet(CompositeGpuProvider.GRACE_MS + 1);
        composite.read();
        assertThat(composite.startedCount()).isEqualTo(2);
        assertThat(smi.started).isTrue();

        lhm.reading = new GpuReading(Double.NaN, 1e9, 8e9, 60, Double.NaN);
        GpuReading merged = composite.read();
        assertThat(merged.temperatureC()).as("prioridade do LHM").isEqualTo(60);
        assertThat(merged.usagePercent()).as("campo vindo do nvidia-smi").isEqualTo(55);
        assertThat(composite.name()).isEqualTo("LHM");

        composite.close();
        assertThat(lhm.closed).isTrue();
        assertThat(smi.closed).isTrue();
    }

    @Test
    void deadSourceStartsTheNextImmediately() {
        FakeProvider dead = new FakeProvider("LHM", GpuReading.EMPTY);
        dead.dead = true;
        FakeProvider next = new FakeProvider("typeperf", new GpuReading(10, Double.NaN, Double.NaN, Double.NaN, Double.NaN));
        CompositeGpuProvider composite = new CompositeGpuProvider(List.of(dead, next), () -> 0L);
        composite.start();
        composite.read();
        assertThat(next.started).isTrue();
        assertThat(composite.read().usagePercent()).isEqualTo(10);
    }

    @Test
    void cleansDriverVersion() {
        assertThat(GpuStatic.cleanDriver("DriverVersion=32.0.21045.29003")).isEqualTo("32.0.21045.29003");
        assertThat(GpuStatic.cleanDriver("unknown")).isEmpty();
    }

    private static final class FakeProvider implements GpuProvider {
        private final String name;
        GpuReading reading;
        boolean started;
        boolean closed;
        boolean dead;

        FakeProvider(String name, GpuReading reading) {
            this.name = name;
            this.reading = reading;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public void start() {
            started = true;
        }

        @Override
        public GpuReading read() {
            return reading;
        }

        @Override
        public boolean isDead() {
            return dead;
        }

        @Override
        public void close() {
            closed = true;
        }
    }
}
