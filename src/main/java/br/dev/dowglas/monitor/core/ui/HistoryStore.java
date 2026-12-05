package br.dev.dowglas.monitor.core.ui;

import br.dev.dowglas.monitor.core.domain.RingBuffer;
import br.dev.dowglas.monitor.core.domain.Snapshot;
import br.dev.dowglas.monitor.core.module.HistorySeries;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One primitive ring buffer per series. Owned by the FX thread (written when a snapshot arrives),
 * so no locking; charts read buffers by index without copying.
 */
public final class HistoryStore {

    private final List<HistorySeries> series;
    private final Map<String, RingBuffer> buffers = new LinkedHashMap<>();
    private int capacity;

    public HistoryStore(List<HistorySeries> series, int capacity) {
        this.series = List.copyOf(series);
        this.capacity = capacity;
        for (HistorySeries s : this.series) {
            buffers.put(s.key(), new RingBuffer(capacity));
        }
    }

    public void append(Snapshot snapshot) {
        for (HistorySeries s : series) {
            buffers.get(s.key()).add(s.extractor().applyAsDouble(snapshot));
        }
    }

    /** Buffer for a series key; throws if unknown (a wiring bug). */
    public RingBuffer buffer(String key) {
        RingBuffer buffer = buffers.get(key);
        if (buffer == null) {
            throw new IllegalArgumentException("série desconhecida: " + key);
        }
        return buffer;
    }

    public int capacity() {
        return capacity;
    }

    /** Resizes every buffer, keeping the most recent points. */
    public void resize(int newCapacity) {
        if (newCapacity == capacity) {
            return;
        }
        capacity = newCapacity;
        buffers.values().forEach(b -> b.resize(newCapacity));
    }
}
