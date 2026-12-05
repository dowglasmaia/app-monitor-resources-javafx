package br.dev.dowglas.monitor.core.domain;

/** Alert rules. Order defines which alert is shown first. */
public enum AlertKind {
    GPU_TEMPERATURE(ResourceKind.GPU, "GPU acima da temperatura", "temperatura", 40, 100),
    GPU_USAGE(ResourceKind.GPU, "GPU acima do limite", "uso", 10, 100),
    CPU_USAGE(ResourceKind.CPU, "CPU acima do limite", "uso", 10, 100),
    MEMORY_USAGE(ResourceKind.MEMORY, "Memória acima do limite", "uso", 10, 100),
    DISK_ACTIVE(ResourceKind.DISK, "Disco acima do limite", "tempo ativo", 10, 100);

    private final ResourceKind resource;
    private final String message;
    private final String metricLabel;
    private final double min;
    private final double max;

    AlertKind(ResourceKind resource, String message, String metricLabel, double min, double max) {
        this.resource = resource;
        this.message = message;
        this.metricLabel = metricLabel;
        this.min = min;
        this.max = max;
    }

    public ResourceKind resource() {
        return resource;
    }

    public String message() {
        return message;
    }

    public String metricLabel() {
        return metricLabel;
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public boolean isTemperature() {
        return this == GPU_TEMPERATURE;
    }

    /** Value this rule watches in a snapshot. */
    public double read(Snapshot snapshot) {
        return isTemperature() ? snapshot.temperature(resource) : snapshot.percent(resource);
    }
}
