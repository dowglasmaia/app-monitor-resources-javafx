package br.dev.dowglas.monitor.modules.fps.collector;

import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.modules.fps.domain.FpsSample;

import java.util.Random;

/** A game around 143 FPS with occasional dips (template values). */
public final class MockFpsProbe implements ResourceProbe {

    private final Random random = new Random(5);
    private long tick;

    @Override
    public ResourceSample sample() {
        tick++;
        double fps = 143 + random.nextGaussian() * 3 - (random.nextInt(25) == 0 ? 40 : 0);
        return new FpsSample(FpsSample.Status.ACTIVE, "ExampleGame.exe", "DirectX 12", 80 + tick,
                fps, 141, 97, 1000 / fps);
    }
}
