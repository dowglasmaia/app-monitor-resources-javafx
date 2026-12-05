package br.dev.dowglas.monitor.core.platform;

import java.util.Locale;

/** Operating system detection. */
public final class Os {

    private static final String NAME = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);

    private Os() {
    }

    public static boolean isWindows() {
        return NAME.startsWith("windows");
    }

    public static boolean isMac() {
        return NAME.startsWith("mac");
    }

    public static boolean isLinux() {
        return NAME.startsWith("linux");
    }
}
