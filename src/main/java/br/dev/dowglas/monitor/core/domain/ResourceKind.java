package br.dev.dowglas.monitor.core.domain;

/** Monitored resources, in the order the dashboard shows them. */
public enum ResourceKind {
    CPU("CPU"),
    MEMORY("Memória"),
    DISK("Disco"),
    NETWORK("Rede"),
    GPU("GPU"),
    FPS("Jogo"),
    JVM("JVM");

    private final String label;

    ResourceKind(String label) {
        this.label = label;
    }

    /** User-facing name (pt-BR). */
    public String label() {
        return label;
    }
}
