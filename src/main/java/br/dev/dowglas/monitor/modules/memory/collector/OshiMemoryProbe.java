package br.dev.dowglas.monitor.modules.memory.collector;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.core.platform.Os;
import br.dev.dowglas.monitor.core.platform.ProcessRunner;
import br.dev.dowglas.monitor.modules.memory.domain.MemorySample;
import br.dev.dowglas.monitor.modules.memory.domain.MemoryStatic;
import com.sun.jna.platform.win32.Psapi;
import oshi.hardware.GlobalMemory;
import oshi.hardware.PhysicalMemory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;

/**
 * Memory from OSHI; system cache from {@code GetPerformanceInfo} (Windows); slot count and form
 * factor from a one-off WMI query on a virtual thread (it takes ~1 s, never on the tick).
 */
public final class OshiMemoryProbe implements ResourceProbe {

    private static final Logger log = LoggerFactory.getLogger(OshiMemoryProbe.class);

    private final ProbeContext context;
    private GlobalMemory memory;
    private volatile MemoryStatic info = MemoryStatic.UNKNOWN;
    private Psapi.PERFORMANCE_INFORMATION perf;

    public OshiMemoryProbe(ProbeContext context) {
        this.context = context;
    }

    @Override
    public void start() {
        memory = context.system().hardware().getMemory();
        List<PhysicalMemory> modules = memory.getPhysicalMemory();
        double installed = 0;
        double speed = Metric.ABSENT;
        String type = "";
        for (PhysicalMemory m : modules) {
            installed += m.getCapacity();
            if (m.getClockSpeed() > 0) {
                speed = m.getClockSpeed() / 1e6;
            }
            if (type.isEmpty() && m.getMemoryType() != null && !"Unknown".equalsIgnoreCase(m.getMemoryType())) {
                type = m.getMemoryType();
            }
        }
        info = new MemoryStatic(installed > 0 ? installed : Metric.ABSENT, speed, modules.size(), 0, type, "");
        if (Os.isWindows()) {
            perf = new Psapi.PERFORMANCE_INFORMATION();
            Thread.ofVirtual().name("memory-slots").start(this::querySlots);
        }
    }

    private void querySlots() {
        String script = "$a=(Get-CimInstance Win32_PhysicalMemoryArray | Measure-Object -Property MemoryDevices -Sum).Sum;"
                + "$f=(Get-CimInstance Win32_PhysicalMemory | Select-Object -First 1).FormFactor;"
                + "Write-Output \"$a;$f\"";
        try {
            ProcessRunner.Result r = ProcessRunner.run(
                    List.of("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", script), Duration.ofSeconds(15));
            if (r.ok()) {
                info = parseSlots(r.stdout().strip(), info);
            }
        } catch (Exception e) {
            log.debug("Consulta de slots de memória falhou: {}", e.toString());
        }
    }

    /** Parses "4;8" (slots;WMI form factor). */
    static MemoryStatic parseSlots(String output, MemoryStatic base) {
        String[] parts = output.split(";");
        if (parts.length < 2) {
            return base;
        }
        int slots;
        try {
            slots = Integer.parseInt(parts[0].trim());
        } catch (NumberFormatException e) {
            slots = 0;
        }
        String form = switch (parts[1].trim()) {
            case "8" -> "DIMM";
            case "12" -> "SO-DIMM";
            case "13" -> "SRIMM";
            default -> "";
        };
        return base.withSlots(Math.max(slots, base.slotsUsed()), form);
    }

    @Override
    public ResourceSample sample() {
        double total = memory.getTotal();
        double available = memory.getAvailable();
        double cache = Metric.ABSENT;
        if (perf != null && Psapi.INSTANCE.GetPerformanceInfo(perf, perf.size())) {
            cache = perf.SystemCache.doubleValue() * perf.PageSize.doubleValue();
        }
        return MemorySample.of(total, available, cache, info);
    }
}
