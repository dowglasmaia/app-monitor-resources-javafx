package br.dev.dowglas.monitor.core.platform;

import java.nio.file.Path;

/**
 * Where the app reads and writes files.
 * <ul>
 *   <li>user data: {@code ~/.monitor-recursos} (settings, extracted scripts)</li>
 *   <li>third-party tools: {@code -Dmonitor.thirdparty} (set by the packaged launcher) or {@code ./third-party}</li>
 * </ul>
 */
public record AppPaths(Path userDir, Path thirdPartyDir) {

    public static AppPaths fromEnvironment() {
        Path user = Path.of(System.getProperty("user.home"), ".monitor-recursos");
        String tp = System.getProperty("monitor.thirdparty");
        Path thirdParty = tp == null || tp.isBlank() ? Path.of("third-party").toAbsolutePath() : Path.of(tp);
        return new AppPaths(user, thirdParty);
    }

    public Path settingsFile() {
        return userDir.resolve("settings.json");
    }

    public Path binDir() {
        return userDir.resolve("bin");
    }

    public Path lhmDir() {
        return thirdPartyDir.resolve("lhm");
    }

    public Path presentMon() {
        return thirdPartyDir.resolve("presentmon").resolve("PresentMon.exe");
    }
}
