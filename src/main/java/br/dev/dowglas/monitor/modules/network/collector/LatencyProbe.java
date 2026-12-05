package br.dev.dowglas.monitor.modules.network.collector;

import br.dev.dowglas.monitor.core.domain.Metric;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;

/**
 * Measures round trip to the default gateway every few seconds on a virtual thread, using a TCP
 * connect to port 53: both an accepted connection and an immediate refusal (RST) take one round
 * trip. Traffic stays on the local network; no admin rights or ICMP needed.
 */
public final class LatencyProbe implements AutoCloseable {

    private static final int PORT = 53;
    private static final int TIMEOUT_MS = 1000;
    private static final long PERIOD_MS = 5000;

    private final String host;
    private volatile double latencyMs = Metric.ABSENT;
    private volatile boolean running = true;
    private Thread thread;

    public LatencyProbe(String host) {
        this.host = host;
    }

    public void start() {
        if (host == null || host.isBlank()) {
            return;
        }
        thread = Thread.ofVirtual().name("latency-probe").start(() -> {
            while (running) {
                latencyMs = measure();
                try {
                    Thread.sleep(PERIOD_MS);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
    }

    private double measure() {
        long start = System.nanoTime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, PORT), TIMEOUT_MS);
        } catch (ConnectException refused) {
            // RST arrived: still a full round trip
        } catch (SocketTimeoutException timeout) {
            return Metric.ABSENT;
        } catch (IOException other) {
            return Metric.ABSENT;
        }
        return (System.nanoTime() - start) / 1e6;
    }

    /** Last measured latency in ms, or absent. */
    public double latencyMs() {
        return latencyMs;
    }

    @Override
    public void close() {
        running = false;
        if (thread != null) {
            thread.interrupt();
        }
    }
}
