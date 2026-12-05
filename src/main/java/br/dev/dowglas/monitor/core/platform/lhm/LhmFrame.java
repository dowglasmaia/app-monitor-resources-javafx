package br.dev.dowglas.monitor.core.platform.lhm;

import br.dev.dowglas.monitor.core.domain.Metric;

import java.util.List;
import java.util.Locale;

/** All sensor readings from one bridge line, with lookup helpers. */
public record LhmFrame(long epochMillis, boolean admin, List<LhmReading> readings) {

    public LhmFrame {
        readings = List.copyOf(readings);
    }

    /**
     * First value matching the hardware type prefix (e.g. "Cpu", "Gpu"), sensor type and sensor name
     * (case-insensitive substring), or absent.
     */
    public double find(String hardwarePrefix, String sensorType, String nameContains) {
        String needle = nameContains.toLowerCase(Locale.ROOT);
        for (LhmReading r : readings) {
            if (r.hardwareType().startsWith(hardwarePrefix)
                    && r.sensorType().equals(sensorType)
                    && r.sensorName().toLowerCase(Locale.ROOT).contains(needle)) {
                return r.value();
            }
        }
        return Metric.ABSENT;
    }

    /** Same as {@link #find} but restricted to one hardware name. */
    public double find(String hardwarePrefix, String hardwareName, String sensorType, String nameContains) {
        String needle = nameContains.toLowerCase(Locale.ROOT);
        for (LhmReading r : readings) {
            if (r.hardwareType().startsWith(hardwarePrefix)
                    && r.hardwareName().equals(hardwareName)
                    && r.sensorType().equals(sensorType)
                    && r.sensorName().toLowerCase(Locale.ROOT).contains(needle)) {
                return r.value();
            }
        }
        return Metric.ABSENT;
    }

    /** Distinct hardware names for a type prefix, in report order. */
    public List<String> hardwareNames(String hardwarePrefix) {
        return readings.stream()
                .filter(r -> r.hardwareType().startsWith(hardwarePrefix))
                .map(LhmReading::hardwareName)
                .distinct()
                .toList();
    }

    public String hardwareType(String hardwareName) {
        for (LhmReading r : readings) {
            if (r.hardwareName().equals(hardwareName)) {
                return r.hardwareType();
            }
        }
        return "";
    }
}
