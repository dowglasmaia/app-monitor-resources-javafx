package br.dev.dowglas.monitor.modules.network.collector;

import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.modules.network.domain.NetworkSample;

import java.util.Random;

/** Bursty download around 42 Mb/s, upload around 6 Mb/s. */
public final class MockNetworkProbe implements ResourceProbe {

    private final Random random = new Random(11);
    private long tick;

    @Override
    public ResourceSample sample() {
        tick++;
        double downMbps = Math.max(1, 42 + Math.sin(tick / 6.0) * 18 + random.nextGaussian() * 8);
        double upMbps = Math.max(0.2, 6 + random.nextGaussian() * 1.5);
        return new NetworkSample("Intel(R) Ethernet Connection I219-V", 1e9,
                downMbps * 1e6 / 8, upMbps * 1e6 / 8, 14 + random.nextGaussian());
    }
}
