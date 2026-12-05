package br.dev.dowglas.monitor.modules.fps.domain;

import br.dev.dowglas.monitor.core.domain.Metric;
import br.dev.dowglas.monitor.core.domain.ResourceKind;
import br.dev.dowglas.monitor.core.domain.ResourceSample;

/** Frame rate of the detected game, or the reason there is none. */
public record FpsSample(Status status,
                        String game,
                        String api,
                        long sessionSeconds,
                        double fpsNow,
                        double fpsAverage,
                        double onePercentLow,
                        double frameTimeMs) implements ResourceSample {

    public enum Status {
        ACTIVE("Jogo em execução"),
        STARTING("Iniciando captura de frames"),
        NO_GAME("Nenhum jogo detectado"),
        NEEDS_ADMIN("Execute como administrador para medir o FPS"),
        UNAVAILABLE("Medição de FPS indisponível");

        private final String message;

        Status(String message) {
            this.message = message;
        }

        public String message() {
            return message;
        }
    }

    public static FpsSample none(Status status) {
        return new FpsSample(status, "", "", 0, Metric.ABSENT, Metric.ABSENT, Metric.ABSENT, Metric.ABSENT);
    }

    @Override
    public ResourceKind kind() {
        return ResourceKind.FPS;
    }

    @Override
    public double percent() {
        return Metric.ABSENT;
    }

    public boolean active() {
        return status == Status.ACTIVE;
    }

    /** PresentMon runtime → label ("DXGI" → "DirectX"). */
    public static String apiLabel(String runtime) {
        if (runtime == null) {
            return "";
        }
        return switch (runtime.toUpperCase(java.util.Locale.ROOT)) {
            case "DXGI" -> "DirectX";
            case "D3D9" -> "Direct3D 9";
            case "OTHER" -> "Vulkan/OpenGL";
            default -> runtime;
        };
    }

    /** Which part limits the frame rate: "GPU", "CPU" or absent. */
    public static String bottleneck(double gpuPercent, double busiestThreadPercent) {
        if (!Double.isNaN(gpuPercent) && gpuPercent >= 95) {
            return "GPU";
        }
        if (!Double.isNaN(busiestThreadPercent) && busiestThreadPercent >= 90) {
            return "CPU";
        }
        return "";
    }
}
