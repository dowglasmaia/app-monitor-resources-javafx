package br.dev.dowglas.monitor.modules.network.collector;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceSample;
import br.dev.dowglas.monitor.core.module.ProbeContext;
import br.dev.dowglas.monitor.core.module.ResourceProbe;
import br.dev.dowglas.monitor.modules.network.domain.NetworkSample;
import oshi.hardware.NetworkIF;

import java.util.List;

/**
 * Throughput of the busiest physical interface that is up and has an IPv4 address (re-selected
 * every 30 s, so switching from cable to Wi-Fi is picked up).
 */
public final class OshiNetworkProbe implements ResourceProbe {

    private static final long RESELECT_MS = 30_000;

    private final ProbeContext context;
    private NetworkIF active;
    private long prevRecv;
    private long prevSent;
    private long prevNanos;
    private long selectedAt;
    private LatencyProbe latency;

    public OshiNetworkProbe(ProbeContext context) {
        this.context = context;
    }

    @Override
    public void start() {
        select();
        String gateway = context.system().operatingSystem().getNetworkParams().getIpv4DefaultGateway();
        latency = new LatencyProbe(gateway);
        latency.start();
    }

    private void select() {
        selectedAt = System.currentTimeMillis();
        List<NetworkIF> all = context.system().hardware().getNetworkIFs(false);
        NetworkIF best = null;
        long bestBytes = -1;
        for (NetworkIF nif : all) {
            if (nif.getIfOperStatus() != NetworkIF.IfOperStatus.UP || nif.getIPv4addr().length == 0
                    || nif.isKnownVmMacAddr() || nif.getSpeed() <= 0) {
                continue;
            }
            long bytes = nif.getBytesRecv() + nif.getBytesSent();
            if (bytes > bestBytes) {
                best = nif;
                bestBytes = bytes;
            }
        }
        if (best != null && (active == null || !best.getName().equals(active.getName()))) {
            active = best;
            prevRecv = best.getBytesRecv();
            prevSent = best.getBytesSent();
            prevNanos = System.nanoTime();
        }
    }

    @Override
    public ResourceSample sample() {
        if (System.currentTimeMillis() - selectedAt > RESELECT_MS) {
            select();
        }
        if (active == null) {
            return new NetworkSample("", Metric.ABSENT, Metric.ABSENT, Metric.ABSENT, latency == null ? Metric.ABSENT : latency.latencyMs());
        }
        active.updateAttributes();
        long now = System.nanoTime();
        double elapsedS = (now - prevNanos) / 1e9;
        long recv = active.getBytesRecv();
        long sent = active.getBytesSent();
        double down = elapsedS > 0 && recv >= prevRecv ? (recv - prevRecv) / elapsedS : Metric.ABSENT;
        double up = elapsedS > 0 && sent >= prevSent ? (sent - prevSent) / elapsedS : Metric.ABSENT;
        prevRecv = recv;
        prevSent = sent;
        prevNanos = now;
        return new NetworkSample(active.getDisplayName(), active.getSpeed(), down, up, latency.latencyMs());
    }

    @Override
    public void close() {
        if (latency != null) {
            latency.close();
        }
    }
}
