package br.dev.dowglas.monitor.core.settings;

import br.dev.dowglas.monitor.core.domain.AlertKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SettingsRepositoryTest {

    @TempDir
    Path dir;

    @Test
    void missingFileGivesDefaults() {
        assertThat(new SettingsRepository(dir.resolve("settings.json")).load()).isEqualTo(Settings.DEFAULTS);
    }

    @Test
    void roundTrip() throws Exception {
        SettingsRepository repo = new SettingsRepository(dir.resolve("sub").resolve("settings.json"));
        Settings s = Settings.DEFAULTS.withInterval(2000).withHistoryMinutes(8).withLimit(AlertKind.GPU_TEMPERATURE, 75);
        repo.save(s);
        assertThat(repo.load()).isEqualTo(s);
        assertThat(Files.list(repo.file().getParent())).noneMatch(p -> p.toString().endsWith(".tmp"));
    }

    @Test
    void corruptFileIsBackedUpAndReplacedByDefaults() throws Exception {
        Path file = dir.resolve("settings.json");
        Files.writeString(file, "{ isto não é json");
        assertThat(new SettingsRepository(file).load()).isEqualTo(Settings.DEFAULTS);
        assertThat(dir.resolve("settings.json.bak")).hasContent("{ isto não é json");
    }

    @Test
    void unknownFieldsAreIgnoredAndOutOfRangeValuesSanitized() throws Exception {
        Path file = dir.resolve("settings.json");
        Files.writeString(file, """
                {"intervalMs": 1234, "historyMinutes": 99, "theme": "light",
                 "limits": {"cpu": 5, "memory": 70, "diskActive": 0, "gpu": 150, "gpuTemperature": 77}}
                """);
        Settings s = new SettingsRepository(file).load();
        assertThat(s.intervalMs()).isEqualTo(1000);
        assertThat(s.historyMinutes()).isEqualTo(Settings.MAX_HISTORY_MINUTES);
        assertThat(s.limits().cpu()).isEqualTo(10);
        assertThat(s.limits().memory()).isEqualTo(70);
        assertThat(s.limits().diskActive()).isEqualTo(90);
        assertThat(s.limits().gpu()).isEqualTo(100);
        assertThat(s.limits().gpuTemperature()).isEqualTo(77);
    }

    @Test
    void serviceNotifiesOnlyOnChangeAndFlushesOnClose() {
        Path file = dir.resolve("settings.json");
        List<Settings> seen = new ArrayList<>();
        try (SettingsService service = new SettingsService(new SettingsRepository(file))) {
            service.addListener(seen::add);
            service.update(s -> s.withInterval(500));
            service.update(s -> s.withInterval(500));
            service.update(s -> s.withHistoryMinutes(3));
        }
        assertThat(seen).hasSize(2);
        assertThat(new SettingsRepository(file).load().historyMinutes()).isEqualTo(3);
        assertThat(new SettingsRepository(file).load().intervalMs()).isEqualTo(500);
    }

    @Test
    void historyCapacity() {
        assertThat(Settings.DEFAULTS.historyCapacity()).isEqualTo(300);
        assertThat(Settings.DEFAULTS.withInterval(500).historyCapacity()).isEqualTo(600);
    }
}
