package br.dev.dowglas.monitor.modules.gpu.collector;

import br.dev.dowglas.monitor.modules.gpu.domain.GpuReading;

/** One source of live GPU values. {@link #read()} only returns cached data and never blocks. */
public interface GpuProvider extends AutoCloseable {

    String name();

    void start();

    GpuReading read();

    /** True when the source can no longer deliver (missing tool, repeated failures). */
    boolean isDead();

    @Override
    void close();
}
