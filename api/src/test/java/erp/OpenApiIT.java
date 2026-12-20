package erp;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class OpenApiIT extends AccountsSupport {

    private static final Path FILE = Path.of("openapi.json");

    /** The front end generates its client from the file. */
    @Test
    void fileDescribesTheCurrentApi() throws Exception {
        var response = get("/v3/api-docs");
        assertThat(response.statusCode()).isEqualTo(200);
        if (Boolean.getBoolean("openapi.update")) {
            Files.writeString(FILE, response.body().replace("\r\n", "\n").stripTrailing() + "\n");
        }

        assertThat(JSON.readTree(Files.readString(FILE)))
                .as("Run: ./mvnw verify -Dopenapi.update=true")
                .isEqualTo(JSON.readTree(response.body()));
    }

    @Test
    void describesCodesAndErrors() throws Exception {
        var schemas = json(get("/v3/api-docs")).get("components").get("schemas");

        assertThat(
                        schemas.get("MeResponse")
                                .get("properties")
                                .get("permissions")
                                .get("items")
                                .get("enum")
                                .size())
                .isEqualTo(15);
        assertThat(schemas.get("Problem").get("properties").has("errors")).isTrue();
        assertThat(json(get("/v3/api-docs")).get("paths").propertyNames())
                .allMatch(path -> path.startsWith("/api/"));
    }
}
