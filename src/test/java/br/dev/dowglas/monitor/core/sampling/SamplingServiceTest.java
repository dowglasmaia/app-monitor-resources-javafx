package br.dev.dowglas.monitor.core.sampling;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.Snapshot;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.testing.TestSample;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SamplingServiceTest {

    @Test
    void oneSnapshotPerTickWithEveryProbe() {
        ResourceProbe cpu = mock(ResourceProbe.class);
        ResourceProbe gpu = mock(ResourceProbe.class);
        when(cpu.sample()).thenReturn(TestSample.of(ResourceKind.CPU, 40));
        when(gpu.sample()).thenReturn(TestSample.of(ResourceKind.GPU, 90));
        SnapshotPublisher publisher = mock(SnapshotPublisher.class);
        SamplingService service = new SamplingService(List.of(cpu, gpu), publisher, 1000, () -> 42L);

        service.tick();

        ArgumentCaptor<Snapshot> captor = ArgumentCaptor.forClass(Snapshot.class);
        verify(publisher, times(1)).publish(captor.capture());
        Snapshot snap = captor.getValue();
        assertThat(snap.epochMillis()).isEqualTo(42L);
        assertThat(snap.percent(ResourceKind.CPU)).isEqualTo(40);
        assertThat(snap.percent(ResourceKind.GPU)).isEqualTo(90);
        service.close();
    }

    @Test
    void aFailingProbeDoesNotStopTheOthers() {
        ResourceProbe broken = mock(ResourceProbe.class);
        ResourceProbe cpu = mock(ResourceProbe.class);
        when(broken.sample()).thenThrow(new IllegalStateException("sensor"));
        when(cpu.sample()).thenReturn(TestSample.of(ResourceKind.CPU, 12));
        List<Snapshot> published = new ArrayList<>();
        SamplingService service = new SamplingService(List.of(broken, cpu), published::add, 1000, () -> 0L);

        service.tick();
        service.tick();

        assertThat(published).hasSize(2);
        assertThat(published.get(1).percent(ResourceKind.CPU)).isEqualTo(12);
        assertThat(published.get(1).get(ResourceKind.GPU)).isNull();
        service.close();
    }

    @Test
    void startsProbesTicksAndClosesThemOnTheSamplerThread() throws Exception {
        ResourceProbe probe = mock(ResourceProbe.class);
        List<String> threads = new CopyOnWriteArrayList<>();
        when(probe.sample()).thenAnswer(inv -> {
            threads.add(Thread.currentThread().getName());
            return TestSample.of(ResourceKind.CPU, 1);
        });
        CountDownLatch ticks = new CountDownLatch(3);
        SamplingService service = new SamplingService(List.of(probe), s -> ticks.countDown(), 500);
        service.start();
        service.setInterval(20); // reschedules at runtime
        assertThat(ticks.await(3, TimeUnit.SECONDS)).isTrue();
        assertThat(service.intervalMs()).isEqualTo(20);
        service.close();

        verify(probe).start();
        verify(probe, atLeast(3)).sample();
        verify(probe).close();
        assertThat(threads).containsOnly("monitor-sampler");
        long after = service.ticks();
        Thread.sleep(100);
        assertThat(service.ticks()).as("nenhum tick depois de fechar").isEqualTo(after);
    }

    @Test
    void coalescingPublisherKeepsOnlyTheNewestPendingSnapshot() {
        List<Runnable> queued = new ArrayList<>();
        Executor ui = queued::add;
        List<Snapshot> consumed = new ArrayList<>();
        CoalescingPublisher publisher = new CoalescingPublisher(ui, consumed::add);

        Snapshot a = TestSample.snapshot(1);
        Snapshot b = TestSample.snapshot(2);
        Snapshot c = TestSample.snapshot(3);
        publisher.publish(a);
        publisher.publish(b); // UI has not run yet: replaces a, no new task
        assertThat(queued).hasSize(1);
        queued.remove(0).run();
        assertThat(consumed).containsExactly(b);

        publisher.publish(c);
        assertThat(queued).hasSize(1);
        queued.remove(0).run();
        assertThat(consumed).containsExactly(b, c);
    }
}
