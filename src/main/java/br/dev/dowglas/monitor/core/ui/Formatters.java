package br.dev.dowglas.monitor.core.ui;

/**
 * pt-BR number formatting for hot paths: decimal comma, no thousands separator, "—" for absent (NaN).
 * Hand-rolled instead of {@code DecimalFormat}/{@code String.format} to avoid locale lookups and
 * formatter objects on every tick.
 */
public final class Formatters {

    public static final String ABSENT = "—";
    private static final double KB = 1024;
    private static final double MB = KB * 1024;
    private static final double GB = MB * 1024;
    private static final double TB = GB * 1024;

    private Formatters() {
    }

    /** {@code value} rounded to {@code decimals} places with a decimal comma. */
    public static String fixed(double value, int decimals) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return ABSENT;
        }
        long scale = 1;
        for (int i = 0; i < decimals; i++) {
            scale *= 10;
        }
        long scaled = Math.round(Math.abs(value) * scale);
        boolean negative = value < 0 && scaled != 0;
        long whole = scaled / scale;
        StringBuilder sb = new StringBuilder(12);
        if (negative) {
            sb.append('-');
        }
        sb.append(whole);
        if (decimals > 0) {
            sb.append(',');
            String frac = Long.toString(scaled % scale);
            for (int i = frac.length(); i < decimals; i++) {
                sb.append('0');
            }
            sb.append(frac);
        }
        return sb.toString();
    }

    public static String integer(double value) {
        return fixed(value, 0);
    }

    /** One decimal below 10, none from 10 up ("4,0" / "16"). */
    public static String compact(double value) {
        if (Double.isNaN(value)) {
            return ABSENT;
        }
        return Math.abs(value) < 10 ? fixed(value, 1) : fixed(value, 0);
    }

    /** Bytes with the best unit: "512 KB", "4,0 MB", "18,4 GB", "1,6 TB". */
    public static String bytes(double bytes) {
        if (Double.isNaN(bytes)) {
            return ABSENT;
        }
        if (bytes >= TB) {
            return compact(bytes / TB) + " TB";
        }
        if (bytes >= GB) {
            return compact(bytes / GB) + " GB";
        }
        if (bytes >= MB) {
            return compact(bytes / MB) + " MB";
        }
        return compact(bytes / KB) + " KB";
    }

    /** "18,4 de 32 GB" (memory) — used with one decimal, total rounded. */
    public static String usedOfTotalGb(double usedBytes, double totalBytes) {
        if (Double.isNaN(usedBytes) || Double.isNaN(totalBytes)) {
            return ABSENT;
        }
        return fixed(usedBytes / GB, 1) + " de " + integer(totalBytes / GB) + " GB";
    }

    /** "310 de 500 GB" or "1,6 de 4 TB" (volumes) — unit chosen by the total. */
    public static String usedOfTotal(double usedBytes, double totalBytes) {
        if (Double.isNaN(usedBytes) || Double.isNaN(totalBytes)) {
            return ABSENT;
        }
        if (totalBytes >= TB) {
            return compact(usedBytes / TB) + " de " + compact(totalBytes / TB) + " TB";
        }
        return integer(usedBytes / GB) + " de " + integer(totalBytes / GB) + " GB";
    }

    /** Megabytes per second without unit ("84"). */
    public static String megabytesPerSecond(double bytesPerSecond) {
        return Double.isNaN(bytesPerSecond) ? ABSENT : compact(bytesPerSecond / MB);
    }

    /** Megabits per second without unit ("42"). */
    public static String megabitsPerSecond(double bytesPerSecond) {
        return Double.isNaN(bytesPerSecond) ? ABSENT : compact(bytesPerSecond * 8 / 1_000_000);
    }

    /** Hertz to GHz with two decimals ("4,29"). */
    public static String ghz(double hz) {
        return Double.isNaN(hz) || hz <= 0 ? ABSENT : fixed(hz / 1e9, 2);
    }

    public static String celsius(double c) {
        return Double.isNaN(c) ? ABSENT : integer(c) + " °C";
    }

    public static String watts(double w) {
        return Double.isNaN(w) ? ABSENT : integer(w) + " W";
    }

    public static String millis(double ms) {
        return Double.isNaN(ms) ? ABSENT : integer(ms) + " ms";
    }

    /** "45 s", "1 min 20 s", "2 h 05 min". */
    public static String duration(long seconds) {
        if (seconds < 0) {
            return ABSENT;
        }
        if (seconds < 60) {
            return seconds + " s";
        }
        if (seconds < 3600) {
            return (seconds / 60) + " min " + (seconds % 60) + " s";
        }
        long minutes = (seconds % 3600) / 60;
        return (seconds / 3600) + " h " + (minutes < 10 ? "0" : "") + minutes + " min";
    }

    /** Interval label: "500 ms", "1 s", "2 s". */
    public static String interval(int ms) {
        return ms < 1000 ? ms + " ms" : fixed(ms / 1000.0, ms % 1000 == 0 ? 0 : 1) + " s";
    }
}
