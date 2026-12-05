package br.dev.dowglas.monitor.modules.gpu.collector;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.platform.lhm.LhmBridge;
import br.dev.dowglas.monitor.core.platform.lhm.LhmFrame;
import br.dev.dowglas.monitor.modules.gpu.domain.GpuReading;

import java.util.List;

/** GPU values from LibreHardwareMonitor (AMD via ADL, NVIDIA via NVAPI, Intel). */
public final class LhmGpuProvider implements GpuProvider {

    private static final double MIB = 1024d * 1024;

    private final LhmBridge bridge;
    private final String preferredName;

    public LhmGpuProvider(LhmBridge bridge, String preferredName) {
        this.bridge = bridge;
        this.preferredName = preferredName == null ? "" : preferredName;
    }

    @Override
    public String name() {
        return "LibreHardwareMonitor";
    }

    @Override
    public void start() {
        bridge.start();
    }

    @Override
    public GpuReading read() {
        LhmFrame frame = bridge.latest();
        return frame == null ? GpuReading.EMPTY : fromFrame(frame, preferredName);
    }

    /** Picks the GPU (preferred name, else a discrete one) and maps its sensors. */
    public static GpuReading fromFrame(LhmFrame frame, String preferredName) {
        String gpu = pickGpu(frame, preferredName);
        if (gpu == null) {
            return GpuReading.EMPTY;
        }
        double core = frame.find("Gpu", gpu, "Load", "GPU Core");
        double d3d = frame.find("Gpu", gpu, "Load", "D3D 3D");
        double usage = Double.isNaN(core) ? d3d : Double.isNaN(d3d) ? core : Math.max(core, d3d);
        double used = frame.find("Gpu", gpu, "SmallData", "GPU Memory Used");
        double total = frame.find("Gpu", gpu, "SmallData", "GPU Memory Total");
        double temp = Metric.positiveOrAbsent(frame.find("Gpu", gpu, "Temperature", "GPU Core"));
        double power = frame.find("Gpu", gpu, "Power", "GPU Package");
        if (Double.isNaN(power)) {
            power = frame.find("Gpu", gpu, "Power", "GPU Power");
        }
        return new GpuReading(Metric.clampPercent(usage),
                Double.isNaN(used) ? Metric.ABSENT : used * MIB,
                Double.isNaN(total) ? Metric.ABSENT : total * MIB,
                temp,
                Double.isNaN(power) || power < 0 ? Metric.ABSENT : power);
    }

    static String pickGpu(LhmFrame frame, String preferredName) {
        List<String> names = frame.hardwareNames("Gpu");
        if (names.isEmpty()) {
            return null;
        }
        for (String n : names) {
            if (!preferredName.isEmpty() && (n.equalsIgnoreCase(preferredName) || preferredName.contains(n) || n.contains(preferredName))) {
                return n;
            }
        }
        for (String n : names) {
            String type = frame.hardwareType(n);
            if (type.equals("GpuNvidia") || type.equals("GpuAmd")) {
                return n;
            }
        }
        return names.get(0);
    }

    @Override
    public boolean isDead() {
        LhmBridge.Status s = bridge.status();
        return s == LhmBridge.Status.UNAVAILABLE || s == LhmBridge.Status.FAILED;
    }

    @Override
    public void close() {
        // the bridge is shared and closed by the application context
    }
}
