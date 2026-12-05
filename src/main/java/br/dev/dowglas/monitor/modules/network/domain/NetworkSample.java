package br.dev.dowglas.monitor.modules.network.domain;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.ResourceSample;

/** Throughput of the active interface (bytes/s) and latency to the default gateway. */
public record NetworkSample(String interfaceName, double linkBitsPerSec, double downBytesPerSec, double upBytesPerSec,
                            double latencyMs) implements ResourceSample {

    @Override
    public ResourceKind kind() {
        return ResourceKind.NETWORK;
    }

    /** Network has no meaningful "usage %" for the donut or alerts. */
    @Override
    public double percent() {
        return Metric.ABSENT;
    }

    public static double toMegabits(double bytesPerSec) {
        return Double.isNaN(bytesPerSec) ? Metric.ABSENT : bytesPerSec * 8 / 1_000_000;
    }

    /** "Link de 1 Gb/s", "Link de 2,5 Gb/s", "Link de 100 Mb/s". */
    public static String linkLabel(double bitsPerSec) {
        if (Double.isNaN(bitsPerSec) || bitsPerSec <= 0) {
            return "";
        }
        if (bitsPerSec >= 1e9) {
            double g = bitsPerSec / 1e9;
            String v = g == Math.rint(g) ? Long.toString((long) g) : Double.toString(Math.round(g * 10) / 10.0).replace('.', ',');
            return "Link de " + v + " Gb/s";
        }
        return "Link de " + Math.round(bitsPerSec / 1e6) + " Mb/s";
    }
}
