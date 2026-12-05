package br.dev.dowglas.monitor.core.domain;

/** Thresholds that raise an alert when exceeded. Usages in %, temperature in °C. */
public record AlertLimits(double cpu, double memory, double diskActive, double gpu, double gpuTemperature) {

    public static final AlertLimits DEFAULTS = new AlertLimits(85, 85, 90, 85, 80);

    public double limitFor(AlertKind kind) {
        return switch (kind) {
            case CPU_USAGE -> cpu;
            case MEMORY_USAGE -> memory;
            case DISK_ACTIVE -> diskActive;
            case GPU_USAGE -> gpu;
            case GPU_TEMPERATURE -> gpuTemperature;
        };
    }

    public AlertLimits with(AlertKind kind, double value) {
        return switch (kind) {
            case CPU_USAGE -> new AlertLimits(value, memory, diskActive, gpu, gpuTemperature);
            case MEMORY_USAGE -> new AlertLimits(cpu, value, diskActive, gpu, gpuTemperature);
            case DISK_ACTIVE -> new AlertLimits(cpu, memory, value, gpu, gpuTemperature);
            case GPU_USAGE -> new AlertLimits(cpu, memory, diskActive, value, gpuTemperature);
            case GPU_TEMPERATURE -> new AlertLimits(cpu, memory, diskActive, gpu, value);
        };
    }
}
