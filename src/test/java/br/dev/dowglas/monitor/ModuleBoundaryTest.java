package br.dev.dowglas.monitor;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Enforces the modular structure by scanning the sources' imports:
 * pure domains, a core that knows no module, modules that do not know each other,
 * and collector/ui separation inside each module.
 */
class ModuleBoundaryTest {

    private static final Path ROOT = Path.of("src", "main", "java", "br", "dev", "dowglas", "monitor");
    private static final String BASE = "br.dev.dowglas.monitor.";
    private static final Pattern IMPORT = Pattern.compile("^import\\s+(?:static\\s+)?([\\w.]+)", Pattern.MULTILINE);

    private record Source(String path, List<String> imports) {
        boolean in(String folder) {
            return path.startsWith(folder);
        }

        String module() {
            String[] parts = path.split("/");
            return parts.length > 2 && parts[0].equals("modules") ? parts[1] : "";
        }
    }

    private static List<Source> sources;

    @BeforeAll
    static void scan() throws IOException {
        try (Stream<Path> files = Files.walk(ROOT)) {
            sources = files.filter(p -> p.toString().endsWith(".java")).map(ModuleBoundaryTest::read).toList();
        }
        assertThat(sources).hasSizeGreaterThan(50);
    }

    private static Source read(Path file) {
        try {
            String text = Files.readString(file);
            List<String> imports = new ArrayList<>();
            Matcher m = IMPORT.matcher(text);
            while (m.find()) {
                imports.add(m.group(1));
            }
            return new Source(ROOT.relativize(file).toString().replace('\\', '/'), imports);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<String> violations(java.util.function.Predicate<Source> scope,
                                           java.util.function.BiPredicate<Source, String> forbidden) {
        List<String> out = new ArrayList<>();
        for (Source s : sources) {
            if (scope.test(s)) {
                for (String imp : s.imports()) {
                    if (forbidden.test(s, imp)) {
                        out.add(s.path() + " -> " + imp);
                    }
                }
            }
        }
        return out;
    }

    @Test
    void domainsArePureJava() {
        List<String> found = violations(
                s -> s.in("core/domain/") || s.path().matches("modules/\\w+/domain/.*"),
                (s, imp) -> imp.startsWith("javafx.") || imp.startsWith("oshi.")
                        || imp.startsWith("com.fasterxml.") || imp.startsWith("com.sun.jna."));
        assertThat(found).isEmpty();
    }

    @Test
    void coreKnowsNoModuleShellOrApp() {
        List<String> found = violations(s -> s.in("core/"),
                (s, imp) -> imp.startsWith(BASE + "modules.") || imp.startsWith(BASE + "shell.") || imp.startsWith(BASE + "app."));
        assertThat(found).isEmpty();
    }

    @Test
    void modulesDoNotImportEachOtherNorTheShell() {
        List<String> found = violations(s -> s.in("modules/"), (s, imp) -> {
            if (imp.startsWith(BASE + "shell.") || imp.startsWith(BASE + "app.")) {
                return true;
            }
            if (!imp.startsWith(BASE + "modules.")) {
                return false;
            }
            String other = imp.substring((BASE + "modules.").length()).split("\\.")[0];
            return !other.equals(s.module());
        });
        assertThat(found).isEmpty();
    }

    @Test
    void collectorsAndViewsStayApart() {
        List<String> found = violations(s -> s.in("modules/"), (s, imp) -> {
            String own = BASE + "modules." + s.module() + ".";
            return (s.path().contains("/collector/") && imp.startsWith(own + "ui."))
                    || (s.path().contains("/ui/") && imp.startsWith(own + "collector."));
        });
        assertThat(found).isEmpty();
    }

    @Test
    void shellUsesOnlyCore() {
        List<String> found = violations(s -> s.in("shell/"),
                (s, imp) -> imp.startsWith(BASE + "modules.") || imp.startsWith(BASE + "app."));
        assertThat(found).isEmpty();
    }

    @Test
    void collectionCodeHasNoJavaFx() {
        List<String> found = violations(
                s -> s.in("core/sampling/") || s.in("core/platform/") || s.in("core/settings/")
                        || s.path().matches("modules/\\w+/collector/.*"),
                (s, imp) -> imp.startsWith("javafx."));
        assertThat(found).isEmpty();
    }
}
