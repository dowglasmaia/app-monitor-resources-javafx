package br.dev.dowglas.monitor.modules.fps.collector;

import br.dev.dowglas.monitor.core.domain.RingBuffer;
import br.dev.dowglas.monitor.modules.fps.domain.FpsSample;
import br.dev.dowglas.monitor.modules.fps.domain.FrameStats;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Collects frames per process (fed by the PresentMon reader thread) and picks the game: the
 * foreground process if it presents at least {@link #MIN_FOREGROUND_FPS}; when the user switches
 * to another window (the Monitor itself, for example) the last process that qualified in the
 * foreground stays selected while it keeps presenting. Background presenters that were never in
 * the foreground (desktop apps animating) are ignored, as are a list of known non-games and the
 * Monitor itself. Rates use PresentMon's own clock when the CSV has one. Synchronized: written by
 * the reader, read by the sampler.
 */
public final class FrameAggregator {

    static final int FRAME_CAPACITY = 2048;
    static final double MIN_FOREGROUND_FPS = 10;
    private static final long ACTIVE_NANOS = 2_000_000_000L;
    private static final long FORGET_NANOS = 10_000_000_000L;

    static final Set<String> EXCLUDED = Set.of(
            "dwm.exe", "explorer.exe", "shellexperiencehost.exe", "startmenuexperiencehost.exe", "searchhost.exe",
            "textinputhost.exe", "applicationframehost.exe", "lockapp.exe", "systemsettings.exe",
            "chrome.exe", "msedge.exe", "firefox.exe", "opera.exe", "brave.exe", "msedgewebview2.exe",
            "discord.exe", "steamwebhelper.exe", "epicwebhelper.exe", "code.exe", "idea64.exe", "claude.exe",
            "java.exe", "javaw.exe", "monitorderecursos.exe", "teams.exe", "ms-teams.exe", "slack.exe",
            "spotify.exe", "obs64.exe", "nvidia overlay.exe", "radeonsoftware.exe", "presentmon.exe");

    private static final class Proc {
        final String app;
        final String runtime;
        final long firstNanos;
        final RingBuffer times = new RingBuffer(FRAME_CAPACITY);
        long lastNanos;
        double windowStart = Double.NaN;
        int windowCount;
        boolean wasForeground;
        long foregroundSeenNanos;
        double rate;
        long totalFrames;
        double totalMs;

        Proc(String app, String runtime, long now) {
            this.app = app;
            this.runtime = runtime;
            this.firstNanos = now;
        }
    }

    private final Map<Integer, Proc> procs = new HashMap<>();
    private final long ownPid;
    private final double[] scratch = new double[FRAME_CAPACITY];
    private final double[] sorted = new double[FRAME_CAPACITY];

    public FrameAggregator(long ownPid) {
        this.ownPid = ownPid;
    }

    public synchronized void onFrame(PresentMonCsvParser.Frame frame, long nowNanos) {
        if (frame.processId() == ownPid || EXCLUDED.contains(frame.application().toLowerCase(Locale.ROOT))) {
            return;
        }
        Proc p = procs.computeIfAbsent(frame.processId(), id -> new Proc(frame.application(), frame.runtime(), nowNanos));
        p.times.add(frame.frameTimeMs());
        p.lastNanos = nowNanos;
        p.totalFrames++;
        p.totalMs += frame.frameTimeMs();
        // 1-second rate windows on PresentMon's clock (ms); arrival time only as a fallback
        double clockMs = Double.isNaN(frame.timeMs()) ? nowNanos / 1e6 : frame.timeMs();
        if (Double.isNaN(p.windowStart) || clockMs < p.windowStart) {
            p.windowStart = clockMs;
            p.windowCount = 0;
            return;
        }
        p.windowCount++;
        double elapsedMs = clockMs - p.windowStart;
        if (elapsedMs >= 1000) {
            p.rate = p.windowCount * 1000.0 / elapsedMs;
            p.windowCount = 0;
            p.windowStart = clockMs;
        }
    }

    /** Current game stats, or {@code null} when nothing qualifies. */
    public synchronized FpsSample select(long foregroundPid, long nowNanos) {
        Proc chosen = null;
        Iterator<Map.Entry<Integer, Proc>> it = procs.entrySet().iterator();
        Proc lastForeground = null;
        while (it.hasNext()) {
            Map.Entry<Integer, Proc> e = it.next();
            Proc p = e.getValue();
            long idle = nowNanos - p.lastNanos;
            if (idle > FORGET_NANOS) {
                it.remove();
                continue;
            }
            if (idle > ACTIVE_NANOS) {
                continue;
            }
            if (e.getKey() == foregroundPid && p.rate >= MIN_FOREGROUND_FPS) {
                chosen = p;
                p.wasForeground = true;
                p.foregroundSeenNanos = nowNanos;
            } else if (p.wasForeground && p.rate > 0
                    && (lastForeground == null || p.foregroundSeenNanos > lastForeground.foregroundSeenNanos)) {
                lastForeground = p;
            }
        }
        if (chosen == null) {
            chosen = lastForeground;
        }
        if (chosen == null) {
            return null;
        }
        int n = chosen.times.size();
        for (int i = 0; i < n; i++) {
            scratch[i] = chosen.times.get(i);
        }
        double average = chosen.totalMs > 0 ? 1000.0 * chosen.totalFrames / chosen.totalMs : Double.NaN;
        return new FpsSample(FpsSample.Status.ACTIVE, chosen.app, FpsSample.apiLabel(chosen.runtime),
                (nowNanos - chosen.firstNanos) / 1_000_000_000L,
                chosen.rate,
                average,
                FrameStats.onePercentLowFps(scratch, n, sorted),
                FrameStats.recentFrameTime(scratch, n, 30));
    }
}
