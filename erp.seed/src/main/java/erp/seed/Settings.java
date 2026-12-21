package erp.seed;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/** The same names as in the API, so both can use one file. */
record Settings(String databaseUrl, String appPassword, String readerPassword, String password) {

    private static final int BCRYPT_BYTES = 72;

    /** The environment wins with the file, which does not have to exist. */
    static Settings load(Path file, Map<String, String> environment) {
        var values = new HashMap<String, String>();
        if (Files.exists(file)) {
            var properties = new Properties();
            try (var reader = Files.newBufferedReader(file)) {
                properties.load(reader);
            } catch (IOException e) {
                throw new SeedException("Cannot read " + file, e);
            }
            properties.forEach((name, value) -> values.put((String) name, (String) value));
        }
        values.putAll(environment);
        return from(values);
    }

    static Settings from(Map<String, String> values) {
        // No default on purpose: accounts with a known password must never appear by accident.
        var password = required(values, "ERP_SEED_PASSWORD");
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_BYTES) {
            throw new SeedException("ERP_SEED_PASSWORD is longer than 72 bytes");
        }
        return new Settings(
                "jdbc:postgresql://%s:%s/%s"
                        .formatted(
                                values.getOrDefault("DB_HOST", "127.0.0.1"),
                                values.getOrDefault("DB_PORT", "7499"),
                                values.getOrDefault("DB_NAME", "erp")),
                required(values, "DB_APP_PASSWORD"),
                required(values, "DB_READER_PASSWORD"),
                password);
    }

    private static String required(Map<String, String> values, String name) {
        var value = values.getOrDefault(name, "").strip();
        if (value.isEmpty()) {
            throw new SeedException("Missing setting " + name);
        }
        return value;
    }

    /** Without the passwords. */
    @Override
    public String toString() {
        return "Settings[" + databaseUrl + "]";
    }
}
