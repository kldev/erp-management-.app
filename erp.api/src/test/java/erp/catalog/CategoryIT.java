package erp.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.ApiSupport;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CategoryIT extends ApiSupport {

    private UUID olga;
    private String key;

    @BeforeEach
    void warehouseKeeper() throws Exception {
        olga = addAccount("olga@example.com", "warehouse");
        key = signIn("olga@example.com");
    }

    @Test
    void createsAnActiveCategory() throws Exception {
        var response = call(key, "POST", "/api/categories", "{\"name\":\" Lampy \"}");

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(json(response).get("version").asLong()).isEqualTo(1);
        assertThat(call(key, "GET", "/api/categories").body())
                .isEqualTo(
                        """
                        [{"id":"%s","name":"Lampy","active":true,"version":1}]\
                        """
                                .formatted(json(response).get("id").asString()));
        assertThat(ADMIN.sql("select created_by from app.categories").query(UUID.class).single())
                .isEqualTo(olga);
    }

    @Test
    void listsAllInPolishOrderAlsoTheInactiveOnes() throws Exception {
        create("Zabawki");
        create("Łóżka");
        var lamps = create("Lampy");
        call(key, "POST", path(lamps) + "/deactivate", "{\"version\":1}");

        assertThat(
                        json(call(key, "GET", "/api/categories"))
                                .valueStream()
                                .map(c -> c.get("name").asString() + " " + c.get("active")))
                .containsExactly("Lampy false", "Łóżka true", "Zabawki true");
    }

    /** Also the name of an inactive category stays taken. */
    @Test
    void aTakenNameIsRefusedRegardlessOfCase() throws Exception {
        var beds = create("Łóżka");
        var lamps = create("Lampy");
        call(key, "POST", path(beds) + "/deactivate", "{\"version\":1}");

        assertRefused(
                call(key, "POST", "/api/categories", "{\"name\":\"ŁÓŻKA\"}"),
                409,
                "category.name_taken");
        assertRefused(
                call(key, "PUT", path(lamps), "{\"version\":1,\"name\":\"łóżka\"}"),
                409,
                "category.name_taken");
        assertThat(json(call(key, "GET", "/api/categories")).size()).isEqualTo(2);
    }

    @Test
    void renames() throws Exception {
        var path = path(create("Lampy"));

        assertVersion(call(key, "PUT", path, "{\"version\":1,\"name\":\"Oświetlenie\"}"), 2);
        assertVersion(call(key, "PUT", path, "{\"version\":1,\"name\":\"Oświetlenie\"}"), 2);
        // Another case of its own name is a change, not a conflict with itself.
        assertVersion(call(key, "PUT", path, "{\"version\":2,\"name\":\"OŚWIETLENIE\"}"), 3);
        assertThat(call(key, "GET", "/api/categories").body()).contains("\"OŚWIETLENIE\"");
    }

    @Test
    void deactivatesAndActivates() throws Exception {
        var path = path(create("Lampy"));

        assertVersion(call(key, "POST", path + "/activate", "{\"version\":1}"), 1);
        assertVersion(call(key, "POST", path + "/deactivate", "{\"version\":1}"), 2);
        assertVersion(call(key, "POST", path + "/deactivate", "{\"version\":1}"), 2);
        assertVersion(call(key, "POST", path + "/activate", "{\"version\":2}"), 3);
        assertThat(call(key, "GET", "/api/categories").body()).contains("\"active\":true");
    }

    @Test
    void wrongDataIsRefused() throws Exception {
        var path = path(create("Lampy"));
        var tooLong = "a".repeat(101);

        assertInvalid(call(key, "POST", "/api/categories", "{}"), "name general.required");
        assertInvalid(
                call(key, "POST", "/api/categories", "{\"name\":\"" + tooLong + "\"}"),
                "name general.too_long");
        assertInvalid(
                call(key, "PUT", path, "{}"), "version general.required", "name general.required");
        assertInvalid(call(key, "POST", path + "/deactivate", "{}"), "version general.required");
        assertInvalid(call(key, "POST", path + "/activate", "{}"), "version general.required");
    }

    @ParameterizedTest
    @CsvSource({"PUT, ''", "POST, /deactivate", "POST, /activate"})
    void staleVersionAndUnknownCategory(String method, String operation) throws Exception {
        var id = create("Lampy");
        // Activating changes something only in an inactive category.
        ADMIN.sql("update app.categories set active = ?")
                .param(!operation.equals("/activate"))
                .update();
        var body = "{\"version\":7,\"name\":\"Inne\"}";

        assertRefused(call(key, method, path(id) + operation, body), 409, "general.stale_version");
        assertRefused(
                call(key, method, path(UUID.randomUUID()) + operation, body),
                404,
                "general.not_found");
        assertThat(ADMIN.sql("select version from app.categories").query(Long.class).single())
                .isEqualTo(1);
    }

    @Test
    void salesOnlyReads() throws Exception {
        var path = path(create("Lampy"));
        addAccount("piotr@example.com", "sales");
        var piotr = signIn("piotr@example.com");
        var body = "{\"version\":1,\"name\":\"Inne\"}";

        assertThat(call(piotr, "GET", "/api/categories").statusCode()).isEqualTo(200);
        assertRefused(call(piotr, "POST", "/api/categories", body), 403, "general.not_allowed");
        assertRefused(call(piotr, "PUT", path, body), 403, "general.not_allowed");
        assertRefused(call(piotr, "POST", path + "/deactivate", body), 403, "general.not_allowed");
        assertRefused(call(piotr, "POST", path + "/activate", body), 403, "general.not_allowed");
        assertRefused(call(null, "GET", "/api/categories"), 401, "general.not_signed_in");
    }

    private UUID create(String name) throws Exception {
        var response = call(key, "POST", "/api/categories", "{\"name\":\"" + name + "\"}");
        assertThat(response.statusCode()).isEqualTo(201);
        return UUID.fromString(json(response).get("id").asString());
    }

    private static String path(UUID id) {
        return "/api/categories/" + id;
    }
}
