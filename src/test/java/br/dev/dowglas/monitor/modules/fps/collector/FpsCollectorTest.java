package br.dev.dowglas.monitor.modules.fps.collector;

import br.dev.dowglas.monitor.modules.fps.domain.FpsSample;
import br.dev.dowglas.monitor.modules.fps.domain.FrameStats;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FpsCollectorTest {

    private static final int OWN_PID = 1;

    @Test
    void parsesPresentMon2Rows() {
        PresentMonCsvParser parser = new PresentMonCsvParser();
        assertThat(parser.accept("Application,ProcessID,SwapChainAddress,PresentRuntime,SyncInterval,PresentFlags,CPUStartTime,FrameTime,CPUBusy,CPUWait")).isNull();
        assertThat(parser.hasHeader()).isTrue();
        PresentMonCsvParser.Frame f = parser.accept("Game.exe,4242,0x1,DXGI,0,0,21.0603,8.1236,1.8909,6.2327");
        assertThat(f.application()).isEqualTo("Game.exe");
        assertThat(f.processId()).isEqualTo(4242);
        assertThat(f.runtime()).isEqualTo("DXGI");
        assertThat(f.frameTimeMs()).isEqualTo(8.1236);
        assertThat(f.timeMs()).isEqualTo(21.0603);
        assertThat(parser.accept("<unknown>,99,0x1,DXGI,0,0,22,8,1,7")).isNull();
        assertThat(parser.accept("Game.exe,4242,0x1,DXGI,0,0,23,0,1,7")).as("frametime inválido").isNull();
        assertThat(parser.accept("Game.exe,4242")).as("linha curta").isNull();
    }

    @Test
    void parsesPresentMon1RowsWithSecondsClock() {
        PresentMonCsvParser parser = new PresentMonCsvParser();
        parser.accept("Application,ProcessID,SwapChainAddress,Runtime,SyncInterval,PresentFlags,AllowsTearing,PresentMode,Dropped,TimeInSeconds,MsBetweenPresents");
        PresentMonCsvParser.Frame f = parser.accept("old.exe,7,0x2,D3D9,1,0,0,Hardware: Legacy Flip,0,1.5,16.6");
        assertThat(f.frameTimeMs()).isEqualTo(16.6);
        assertThat(f.timeMs()).isEqualTo(1500);
        assertThat(f.runtime()).isEqualTo("D3D9");
    }

    @Test
    void frameStats() {
        double[] ft = new double[200];
        java.util.Arrays.fill(ft, 10);
        ft[50] = 40;
        ft[150] = 60;
        double[] scratch = new double[200];
        assertThat(FrameStats.averageFps(new double[] {10, 10}, 2)).isEqualTo(100);
        assertThat(FrameStats.onePercentLowFps(ft, 200, scratch)).isEqualTo(20); // mean of 60 and 40 ms
        assertThat(ft[150]).as("entrada intacta").isEqualTo(60);
        assertThat(FrameStats.recentFrameTime(ft, 200, 10)).isEqualTo(10);
        assertThat(FrameStats.averageFps(ft, 0)).isNaN();
    }

    /** Feeds {@code seconds} of frames at {@code fps}; returns the last clock value (ms). */
    private static double feed(FrameAggregator agg, String app, int pid, double fps, double startMs, double seconds) {
        double ft = 1000 / fps;
        double t = startMs;
        int frames = (int) Math.round(seconds * fps);
        for (int i = 0; i < frames; i++) {
            t += ft;
            // every 100th frame is a stutter, as in a real game
            double frameTime = i % 100 == 99 ? ft * 4 : ft;
            agg.onFrame(new PresentMonCsvParser.Frame(app, pid, "DXGI", frameTime, t), (long) (t * 1e6));
        }
        return t;
    }

    @Test
    void foregroundGameIsMeasuredOnPresentMonsClock() {
        FrameAggregator agg = new FrameAggregator(OWN_PID);
        double end = feed(agg, "Game.exe", 100, 120, 0, 3);
        FpsSample s = agg.select(100, (long) (end * 1e6));
        assertThat(s).isNotNull();
        assertThat(s.game()).isEqualTo("Game.exe");
        assertThat(s.api()).isEqualTo("DirectX");
        assertThat(s.fpsNow()).isCloseTo(120, within(2.0));
        assertThat(s.onePercentLow()).isLessThan(s.fpsAverage());
        // 360 frames: worst 1% = 4 frames = 3 stutters of 33,3 ms + 1 normal 8,3 ms
        assertThat(s.onePercentLow()).isCloseTo(4000 / (3 * 1000 / 30.0 + 1000 / 120.0), within(0.5));
    }

    @Test
    void backgroundPresenterThatWasNeverInFrontIsIgnored() {
        FrameAggregator agg = new FrameAggregator(OWN_PID);
        double end = feed(agg, "DesktopApp.exe", 200, 120, 0, 3);
        assertThat(agg.select(999, (long) (end * 1e6))).isNull();
    }

    @Test
    void gameStaysSelectedAfterSwitchingToAnotherWindow() {
        FrameAggregator agg = new FrameAggregator(OWN_PID);
        double end = feed(agg, "Game.exe", 100, 90, 0, 2);
        assertThat(agg.select(100, (long) (end * 1e6)).game()).isEqualTo("Game.exe");
        end = feed(agg, "Game.exe", 100, 90, end, 2);
        feed(agg, "DesktopApp.exe", 200, 144, 0, end / 1000);
        FpsSample s = agg.select(OWN_PID, (long) (end * 1e6)); // the Monitor is now in front
        assertThat(s.game()).isEqualTo("Game.exe");
    }

    @Test
    void ownProcessExcludedNamesAndIdleGamesAreIgnored() {
        FrameAggregator agg = new FrameAggregator(OWN_PID);
        double end = feed(agg, "java.exe", OWN_PID, 120, 0, 2);
        feed(agg, "chrome.exe", 300, 60, 0, 2);
        assertThat(agg.select(OWN_PID, (long) (end * 1e6))).isNull();
        assertThat(agg.select(300, (long) (end * 1e6))).isNull();

        end = feed(agg, "Game.exe", 100, 60, 0, 2);
        assertThat(agg.select(100, (long) (end * 1e6))).isNotNull();
        assertThat(agg.select(100, (long) ((end + 3000) * 1e6))).as("parou de apresentar há 3 s").isNull();
    }

    @Test
    void sampleHelpers() {
        assertThat(FpsSample.apiLabel("DXGI")).isEqualTo("DirectX");
        assertThat(FpsSample.apiLabel("Other")).isEqualTo("Vulkan/OpenGL");
        assertThat(FpsSample.bottleneck(97, 50)).isEqualTo("GPU");
        assertThat(FpsSample.bottleneck(60, 95)).isEqualTo("CPU");
        assertThat(FpsSample.bottleneck(Double.NaN, Double.NaN)).isEmpty();
        assertThat(FpsSample.none(FpsSample.Status.NO_GAME).active()).isFalse();
    }
}
