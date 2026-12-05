package br.dev.dowglas.monitor.core.domain;

import java.util.Arrays;

/**
 * Fixed-capacity circular buffer of primitive doubles (no boxing). Index 0 is the oldest value.
 * Not thread-safe: the dashboard owns its buffers on the FX thread.
 */
public final class RingBuffer {

    private double[] data;
    private int head;   // next write position
    private int size;

    public RingBuffer(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1: " + capacity);
        }
        this.data = new double[capacity];
    }

    /** Points needed to cover {@code historyMinutes} at one point every {@code intervalMs}. */
    public static int capacityFor(int historyMinutes, int intervalMs) {
        if (historyMinutes < 1 || intervalMs < 1) {
            throw new IllegalArgumentException("history and interval must be positive");
        }
        return Math.max(2, (int) (historyMinutes * 60_000L / intervalMs));
    }

    public void add(double value) {
        data[head] = value;
        head = (head + 1) % data.length;
        if (size < data.length) {
            size++;
        }
    }

    public int size() {
        return size;
    }

    public int capacity() {
        return data.length;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    /** Value at {@code index}, where 0 is the oldest and {@code size()-1} the newest. */
    public double get(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException(index + " of " + size);
        }
        int start = (head - size + data.length) % data.length;
        return data[(start + index) % data.length];
    }

    public double latest() {
        return size == 0 ? Metric.ABSENT : get(size - 1);
    }

    /** Largest present (non-NaN) value, or absent when there is none. */
    public double max() {
        double max = Metric.ABSENT;
        for (int i = 0; i < size; i++) {
            double v = get(i);
            if (!Double.isNaN(v) && (Double.isNaN(max) || v > max)) {
                max = v;
            }
        }
        return max;
    }

    /** Changes capacity keeping the most recent values. */
    public void resize(int newCapacity) {
        if (newCapacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1: " + newCapacity);
        }
        if (newCapacity == data.length) {
            return;
        }
        int keep = Math.min(size, newCapacity);
        double[] next = new double[newCapacity];
        for (int i = 0; i < keep; i++) {
            next[i] = get(size - keep + i);
        }
        data = next;
        size = keep;
        head = keep % newCapacity;
    }

    public void clear() {
        Arrays.fill(data, 0);
        head = 0;
        size = 0;
    }
}
