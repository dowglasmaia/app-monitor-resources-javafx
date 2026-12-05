package br.dev.dowglas.monitor.modules.fps.domain;

import br.dev.dowglas.monitor.core.domain.Metric;

import java.util.Arrays;

/** Frame-time statistics. Frame times in milliseconds. */
public final class FrameStats {

    private FrameStats() {
    }

    /** Average FPS over {@code n} frame times: 1000 / mean frame time. */
    public static double averageFps(double[] frameTimesMs, int n) {
        if (n <= 0) {
            return Metric.ABSENT;
        }
        double sum = 0;
        for (int i = 0; i < n; i++) {
            sum += frameTimesMs[i];
        }
        return sum <= 0 ? Metric.ABSENT : 1000.0 * n / sum;
    }

    /**
     * "1% low": FPS equivalent of the average of the slowest 1% of frames (at least one frame).
     * Sorts {@code scratch} (a copy), never the input.
     */
    public static double onePercentLowFps(double[] frameTimesMs, int n, double[] scratch) {
        if (n <= 0) {
            return Metric.ABSENT;
        }
        System.arraycopy(frameTimesMs, 0, scratch, 0, n);
        Arrays.sort(scratch, 0, n);
        int worst = Math.max(1, (int) Math.ceil(n * 0.01));
        double sum = 0;
        for (int i = n - worst; i < n; i++) {
            sum += scratch[i];
        }
        return sum <= 0 ? Metric.ABSENT : 1000.0 * worst / sum;
    }

    /** Mean of the last {@code count} frame times (frametime shown in the panel). */
    public static double recentFrameTime(double[] frameTimesMs, int n, int count) {
        if (n <= 0) {
            return Metric.ABSENT;
        }
        int from = Math.max(0, n - count);
        double sum = 0;
        for (int i = from; i < n; i++) {
            sum += frameTimesMs[i];
        }
        return sum / (n - from);
    }
}
