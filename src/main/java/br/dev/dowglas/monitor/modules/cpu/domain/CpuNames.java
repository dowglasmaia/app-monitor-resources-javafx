package br.dev.dowglas.monitor.modules.cpu.domain;

import java.util.regex.Pattern;

/** Turns vendor CPU strings into the short form shown in the panel. */
public final class CpuNames {

    private static final Pattern RADEON = Pattern.compile("(?i)\\s+with\\s+Radeon.*$");
    private static final Pattern SUFFIX = Pattern.compile("(?i)(\\s+\\d+-Core Processor|\\s+Processor|\\s+CPU)$");
    private static final Pattern SPACES = Pattern.compile("\\s{2,}");

    private CpuNames() {
    }

    /**
     * "AMD Ryzen 7 5700G with Radeon Graphics" → "AMD Ryzen 7 5700G";
     * "Intel(R) Core(TM) i7-9700K CPU @ 3.60GHz" → "Intel Core i7-9700K".
     */
    public static String clean(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Processador";
        }
        String s = raw.replace("(R)", "").replace("(TM)", "").replace("(tm)", "");
        int at = s.indexOf(" @ ");
        if (at > 0) {
            s = s.substring(0, at);
        }
        s = RADEON.matcher(s).replaceAll("");
        s = SPACES.matcher(s).replaceAll(" ").strip();
        s = SUFFIX.matcher(s).replaceAll("").strip();
        return s.isEmpty() ? "Processador" : s;
    }
}
