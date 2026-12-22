package erp;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import erp.shared.adapter.web.RefusalCodes;
import erp.testing.ApiSupport;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class OpenApiIT extends ApiSupport {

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

        assertThat(schemas.get("Permission").get("enum").size()).isEqualTo(15);
        assertThat(schemas.get("Role").get("enum").size()).isEqualTo(6);
        assertThat(schemas.get("Problem").get("properties").has("errors")).isTrue();
        assertThat(json(get("/v3/api-docs")).get("paths").propertyNames())
                .allMatch(path -> path.startsWith("/api/"));
    }

    /** Finds the classes by name, so a module that does not provide its codes fails here. */
    @Test
    void describesEveryRefusalCode() throws Exception {
        var expected =
                new ClassFileImporter()
                                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                                .importPackages("erp")
                                .stream()
                                .filter(type -> type.getSimpleName().endsWith("Errors"))
                                .flatMap(type -> RefusalCodes.of(type.reflect()).values().stream())
                                // The same code may refuse a field and a whole operation.
                                .distinct()
                                .toList();

        var described =
                json(get("/v3/api-docs"))
                        .get("components")
                        .get("schemas")
                        .get("RefusalCode")
                        .get("enum")
                        .valueStream()
                        .map(JsonNode::asString)
                        .toList();

        assertThat(described).contains("general.invalid_data", "account.email_taken");
        assertThat(described).containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void describesStatusesAndRequiredFields() throws Exception {
        var api = json(get("/v3/api-docs"));
        var paths = api.get("paths");

        assertThat(successOf(paths, "/api/accounts", "post")).containsExactly("201");
        assertThat(successOf(paths, "/api/accounts", "get")).containsExactly("200");
        assertThat(successOf(paths, "/api/auth/sign-in", "post")).containsExactly("204");
        assertThat(successOf(paths, "/api/auth/sign-out", "post")).containsExactly("204");
        assertThat(successOf(paths, "/api/auth/password", "put")).containsExactly("204");
        assertThat(api.get("components").get("schemas").get("AccountResponse").get("required"))
                .hasSize(7);
    }

    /** People and generated clients read the description, so nothing may be left without a text. */
    @Test
    void describesEverythingInWords() throws Exception {
        var api = json(get("/v3/api-docs"));
        var missing = new ArrayList<String>();

        for (var path : api.get("paths").properties()) {
            for (var method : path.getValue().properties()) {
                var name = method.getKey() + " " + path.getKey();
                var operation = method.getValue();
                if (!operation.has("summary")) {
                    missing.add(name);
                }

                for (var parameter : operation.path("parameters")) {
                    if (!parameter.has("description")) {
                        missing.add(name + " " + parameter.get("name").asString());
                    }
                }
            }
        }
        for (var schema : api.get("components").get("schemas").properties()) {
            for (var property : schema.getValue().path("properties").properties()) {
                if (!property.getValue().has("description")) {
                    missing.add(schema.getKey() + "." + property.getKey());
                }
            }
        }

        assertThat(missing).isEmpty();
    }

    @Test
    void describesWhoMayCall() throws Exception {
        var paths = json(get("/v3/api-docs")).get("paths");

        assertThat(paths.at("/~1api~1accounts/get/description").asString())
                .endsWith("Requires `accounts.manage`.");
        assertThat(paths.at("/~1api~1auth~1me/get/description").asString())
                .endsWith("Requires a session.");
        assertThat(paths.at("/~1api~1auth~1sign-in/post/description").asString())
                .endsWith("Needs no session.");
    }

    private static List<String> successOf(JsonNode paths, String path, String method) {
        return paths.get(path).get(method).get("responses").propertyNames().stream()
                .filter(status -> !status.equals("default"))
                .toList();
    }
}
