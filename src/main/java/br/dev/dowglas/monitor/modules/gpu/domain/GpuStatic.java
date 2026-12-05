package br.dev.dowglas.monitor.modules.gpu.domain;

/** GPU facts read once (name, total VRAM, driver version). */
public record GpuStatic(String name, double vramBytes, String driver) {

    public static final GpuStatic UNKNOWN = new GpuStatic("GPU", Double.NaN, "");

    /** "DriverVersion=32.0.21045.29003" → "32.0.21045.29003". */
    public static String cleanDriver(String versionInfo) {
        if (versionInfo == null || versionInfo.isBlank() || "unknown".equalsIgnoreCase(versionInfo)) {
            return "";
        }
        int eq = versionInfo.indexOf('=');
        return (eq >= 0 ? versionInfo.substring(eq + 1) : versionInfo).strip();
    }
}
