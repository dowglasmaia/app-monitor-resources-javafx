package br.dev.dowglas.monitor.core.module;

import br.dev.dowglas.monitor.core.domain.ResourceSample;

/**
 * Reads one resource. {@link #sample()} runs on the sampler thread every tick and must be fast:
 * slow sources (external processes, network) run on their own threads and are only read from a cache here.
 */
public interface ResourceProbe extends AutoCloseable {

    /** One-time setup (static hardware info, background readers). Runs on the sampler thread. */
    default void start() {
    }

    /** Current reading; may return {@code null} if nothing could be read this tick. */
    ResourceSample sample();

    @Override
    default void close() {
    }
}
