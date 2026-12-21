package erp.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SettingsTest {

    private static final Map<String, String> COMPLETE =
            Map.of(
                    "DB_APP_PASSWORD", "secret-app",
                    "DB_READER_PASSWORD", "secret-reader",
                    "ERP_SEED_PASSWORD", "secret-seed");

    @TempDir Path directory;

    @ParameterizedTest
    @ValueSource(strings = {"DB_APP_PASSWORD", "DB_READER_PASSWORD", "ERP_SEED_PASSWORD"})
    void saysWhichPasswordIsMissing(String name) {
        for (var empty : new String[] {null, "", " "}) {
            var values = new HashMap<>(COMPLETE);
            values.put(name, empty == null ? "" : empty);
            assertThatThrownBy(() -> Settings.from(values))
                    .isInstanceOf(SeedException.class)
                    .hasMessage("Missing setting " + name);
        }
    }

    @Test
    void refusesAPasswordThatBCryptWouldCut() {
        var values = new HashMap<>(COMPLETE);
        values.put("ERP_SEED_PASSWORD", "ż".repeat(37));

        assertThatThrownBy(() -> Settings.from(values))
                .isInstanceOf(SeedException.class)
                .hasMessageNotContaining("ż");
    }

    @Test
    void theEnvironmentWinsWithTheFile() throws IOException {
        var file = directory.resolve(".env");
        Files.writeString(
                file,
                """
                # A comment
                DB_PORT=1111
                DB_NAME=other
                DB_APP_PASSWORD=from-file
                """);
        var environment = new HashMap<>(COMPLETE);
        environment.put("DB_PORT", "2222");

        var settings = Settings.load(file, environment);

        assertThat(settings.databaseUrl()).isEqualTo("jdbc:postgresql://127.0.0.1:2222/other");
        assertThat(settings.appPassword()).isEqualTo("secret-app");
    }

    @Test
    void theFileIsNotNeeded() {
        var settings = Settings.load(directory.resolve("missing"), COMPLETE);

        assertThat(settings.databaseUrl()).isEqualTo("jdbc:postgresql://127.0.0.1:7499/erp");
        assertThat(settings.toString()).doesNotContain("secret");
    }
}
