package br.dev.dowglas.monitor.core.ui;

import br.dev.dowglas.monitor.core.domain.ResourceKind;
import javafx.scene.paint.Color;

/** Design tokens from the "Visão geral" template (mirrored in theme.css). */
public final class Theme {

    public static final Color BG = Color.web("#0A0D13");
    public static final Color PANEL = Color.web("#121722");
    public static final Color LINE = Color.web("#232B3D");
    public static final Color TEXT = Color.web("#E8ECF4");
    public static final Color TEXT_2 = Color.web("#9FA9BD");
    public static final Color CPU = Color.web("#5AB0FF");
    public static final Color MEMORY = Color.web("#B58CFF");
    public static final Color DISK = Color.web("#FFA24D");
    public static final Color NETWORK = Color.web("#3FD8C4");
    public static final Color GPU = Color.web("#7BE05A");
    public static final Color ALERT = Color.web("#F5D547");
    public static final Color SECONDARY_SERIES = Color.web("#C9D2E3");

    public static final String UI_FONT = "Inter";
    public static final String NUMBER_FONT = "JetBrains Mono";

    private Theme() {
    }

    public static Color color(ResourceKind kind) {
        return switch (kind) {
            case CPU -> CPU;
            case MEMORY -> MEMORY;
            case DISK -> DISK;
            case NETWORK -> NETWORK;
            case GPU, FPS -> GPU;
            case JVM -> TEXT_2;
        };
    }

    /** CSS hex for inline looked-up colors ("-accent: #5AB0FF;"). */
    public static String hex(Color c) {
        return String.format("#%02X%02X%02X",
                (int) Math.round(c.getRed() * 255), (int) Math.round(c.getGreen() * 255), (int) Math.round(c.getBlue() * 255));
    }
}
