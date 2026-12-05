package br.dev.dowglas.monitor.modules.cpu.collector;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.core.platform.Os;
import br.dev.dowglas.monitor.core.platform.WindowsPdhCounter;
import br.dev.dowglas.monitor.core.platform.lhm.LhmFrame;
import br.dev.dowglas.monitor.modules.cpu.domain.CpuNames;
import br.dev.dowglas.monitor.modules.cpu.domain.CpuSample;
import br.dev.dowglas.monitor.modules.cpu.domain.CpuStatic;
import oshi.hardware.CentralProcessor;

/**
 * CPU usage from OSHI tick deltas (Task Manager compatible), current clock from the Windows
 * "% Processor Performance" counter, temperature and package power from LibreHardwareMonitor.
 */
public final class OshiCpuProbe implements ResourceProbe {

    private final ProbeContext context;
    private CentralProcessor cpu;
    private CpuStatic info = CpuStatic.UNKNOWN;
    private long[] prevTicks;
    private long[][] prevProcTicks;
    private WindowsPdhCounter performance;

    public OshiCpuProbe(ProbeContext context) {
        this.context = context;
    }

    @Override
    public void start() {
        cpu = context.system().hardware().getProcessor();
        info = readStatic(cpu);
        prevTicks = cpu.getSystemCpuLoadTicks();
        prevProcTicks = cpu.getProcessorCpuLoadTicks();
        performance = WindowsPdhCounter.open("\\Processor Information(_Total)\\% Processor Performance");
        context.lhm().start();
    }

    static CpuStatic readStatic(CentralProcessor cpu) {
        CentralProcessor.ProcessorIdentifier id = cpu.getProcessorIdentifier();
        double base = id.getVendorFreq() > 0 ? id.getVendorFreq() : cpu.getMaxFreq();
        double l2 = Metric.ABSENT;
        double l3 = Metric.ABSENT;
        int cores = cpu.getPhysicalProcessorCount();
        for (CentralProcessor.ProcessorCache cache : cpu.getProcessorCaches()) {
            if (cache.getLevel() == 2) {
                // OSHI reports one entry per cache kind; L2 is private per core on current CPUs
                l2 = (double) cache.getCacheSize() * Math.max(1, cores);
            } else if (cache.getLevel() == 3) {
                l3 = cache.getCacheSize();
            }
        }
        return new CpuStatic(CpuNames.clean(id.getName()), cores, cpu.getLogicalProcessorCount(),
                base > 0 ? base : Metric.ABSENT, l2, l3);
    }

    @Override
    public ResourceSample sample() {
        double total = cpu.getSystemCpuLoadBetweenTicks(prevTicks) * 100;
        prevTicks = cpu.getSystemCpuLoadTicks();
        double[] loads = cpu.getProcessorCpuLoadBetweenTicks(prevProcTicks);
        prevProcTicks = cpu.getProcessorCpuLoadTicks();
        for (int i = 0; i < loads.length; i++) {
            loads[i] = Metric.clampPercent(loads[i] * 100);
        }
        LhmFrame frame = context.lhm().latest();
        return new CpuSample(Metric.clampPercent(total), loads, currentHz(frame), temperature(frame),
                frame == null ? Metric.ABSENT : Metric.positiveOrAbsent(frame.find("Cpu", "Power", "Package")), info);
    }

    private double currentHz(LhmFrame frame) {
        if (performance != null && Metric.isPresent(info.baseHz())) {
            double pct = performance.read();
            if (Metric.isPresent(pct) && pct > 0) {
                return info.baseHz() * pct / 100.0;
            }
        }
        if (frame != null) {
            double mhz = Metric.positiveOrAbsent(frame.find("Cpu", "Clock", "Cores (Average)"));
            if (Metric.isPresent(mhz)) {
                return mhz * 1e6;
            }
        }
        return Metric.ABSENT;
    }

    private double temperature(LhmFrame frame) {
        if (frame != null) {
            for (String name : new String[] {"Tctl", "Package", "Core (Tdie)", "CPU Core"}) {
                double t = Metric.positiveOrAbsent(frame.find("Cpu", "Temperature", name));
                if (Metric.isPresent(t)) {
                    return t;
                }
            }
        }
        if (!Os.isWindows()) {
            // On Windows OSHI falls back to slow WMI queries; elsewhere it reads sysfs/SMC cheaply.
            return Metric.positiveOrAbsent(context.system().hardware().getSensors().getCpuTemperature());
        }
        return Metric.ABSENT;
    }

    @Override
    public void close() {
        if (performance != null) {
            performance.close();
        }
    }
}
