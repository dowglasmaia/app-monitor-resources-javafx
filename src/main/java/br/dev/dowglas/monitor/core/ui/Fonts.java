package br.dev.dowglas.monitor.core.ui;

import javafx.scene.text.Font;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;

/** Registers the bundled Inter and JetBrains Mono fonts (CSS falls back to Segoe UI / Consolas). */
public final class Fonts {

    private static final Logger log = LoggerFactory.getLogger(Fonts.class);
    private static final String[] FILES = {
            "Inter-Regular", "Inter-Medium", "Inter-SemiBold", "Inter-Bold",
            "JetBrainsMono-Regular", "JetBrainsMono-Medium", "JetBrainsMono-SemiBold", "JetBrainsMono-Bold"
    };
    private static volatile boolean loaded;

    private Fonts() {
    }

    public static synchronized void load() {
        if (loaded) {
            return;
        }
        int ok = 0;
        for (String file : FILES) {
            try (InputStream in = Fonts.class.getResourceAsStream("/fonts/" + file + ".ttf")) {
                if (in != null && Font.loadFont(in, 12) != null) {
                    ok++;
                }
            } catch (IOException e) {
                log.debug("Fonte {} não carregada: {}", file, e.getMessage());
            }
        }
        loaded = true;
        if (ok < FILES.length) {
            log.warn("{} de {} fontes carregadas; usando fontes do sistema no restante", ok, FILES.length);
        }
    }
}
