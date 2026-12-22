package erp.purchasing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.node.ObjectNode;

class SupplierChangeIT extends SuppliersSupport {

    /** Everything else must stay as it was, and the history shows only what changed. */
    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            quoteCharacter = '`',
            textBlock =
                    """
                    email   | "nowy@example.com" | {"email": {"new": "nowy@example.com", "old": "biuro@example.com"}}
                    email   | ""                 | {"email": {"new": "", "old": "biuro@example.com"}}
                    phone   | "12 345"           | {"phone": {"new": "12 345", "old": "+48 123 456 789"}}
                    phone   | null               | {"phone": {"new": "", "old": "+48 123 456 789"}}
                    address | {"street":"Jasna 5","postalCode":"80-001","city":"Gdańsk","country":"PL"} | {"city": {"new": "Gdańsk", "old": "Katowice"}, "postal_code": {"new": "80-001", "old": "40-001"}}
                    """)
    void changesOnePart(String part, String value, String change) throws Exception {
        var supplier = created(light());
        var before = (ObjectNode) json(call(key, "GET", path(supplier)));
        var body = "{\"version\":1,\"%s\":%s}".formatted(part, value);

        assertVersion(call(key, "PUT", path(supplier) + "/" + part, body), 2);
        // The same once more, with the version from before the change.
        assertVersion(call(key, "PUT", path(supplier) + "/" + part, body), 2);

        var after = (ObjectNode) json(call(key, "GET", path(supplier)));
        if (part.equals("address")) {
            assertThat(after.get(part)).isEqualTo(JSON.readTree(value));
        } else {
            assertThat(after.get(part).asString())
                    .isEqualTo(value.equals("null") ? "" : value.replace("\"", ""));
        }
        assertThat(after.without(List.of(part, "version")))
                .isEqualTo(before.without(List.of(part, "version")));
        assertThat(lastChange(supplier)).isEqualTo(change);
    }

    @Test
    void changesTheNameWithTheTaxNumber() throws Exception {
        var supplier = created(light());
        var before = (ObjectNode) json(call(key, "GET", path(supplier)));
        var german =
                "{\"version\":1,\"name\":\" Licht \",\"taxNumber\":"
                        + taxNumber("DE", "DE 123456789")
                        + "}";

        assertVersion(call(key, "PUT", path(supplier) + "/details", german), 2);
        // The same once more, with the version from before the change.
        assertVersion(call(key, "PUT", path(supplier) + "/details", german), 2);

        var after = (ObjectNode) json(call(key, "GET", path(supplier)));
        assertThat(after.get("name").asString()).isEqualTo("Licht");
        assertThat(after.get("taxNumber")).isEqualTo(taxNumber("DE", "123456789"));
        var changed = List.of("name", "taxNumber", "version");
        assertThat(after.without(changed)).isEqualTo(before.without(changed));
        assertThat(lastChange(supplier))
                .isEqualTo(
                        """
                        {"name": {"new": "Licht", "old": "Światło"}, \
                        "tax_number": {"new": "123456789", "old": "1234563218"}, \
                        "tax_country": {"new": "DE", "old": "PL"}}\
                        """);
        assertThat(
                        ADMIN.sql(
                                        "select actor_id from audit.change_log where operation = 'update'")
                                .query(UUID.class)
                                .single())
                .isEqualTo(jan);
    }

    @Test
    void aWrongPartIsRefused() throws Exception {
        var path = path(created(light()));

        assertInvalid(
                call(key, "PUT", path + "/details", "{}"),
                "version general.required",
                "name general.required",
                "taxNumber.country general.required",
                "taxNumber.number general.required");
        assertInvalid(
                call(key, "PUT", path + "/email", "{\"email\":\"biuro\"}"),
                "version general.required",
                "email general.invalid_format");
        assertInvalid(
                call(key, "PUT", path + "/phone", "{\"phone\":\"ext. 6\"}"),
                "version general.required",
                "phone general.invalid_format");
        assertInvalid(
                call(
                        key,
                        "PUT",
                        path + "/address",
                        "{\"address\":{\"street\":\"Jasna 5\",\"postalCode\":\"40001\",\"country\":\"PL\"}}"),
                "version general.required",
                "address.postalCode general.invalid_format",
                "address.city general.required");
    }

    @Test
    void deactivatesAndActivates() throws Exception {
        var path = path(created(light()));

        assertVersion(call(key, "POST", path + "/activate", "{\"version\":1}"), 1);
        assertVersion(call(key, "POST", path + "/deactivate", "{\"version\":1}"), 2);
        assertVersion(call(key, "POST", path + "/deactivate", "{\"version\":1}"), 2);
        assertThat(json(call(key, "GET", path)).get("active").asBoolean()).isFalse();
        assertVersion(call(key, "POST", path + "/activate", "{\"version\":2}"), 3);
        assertInvalid(call(key, "POST", path + "/deactivate", "{}"), "version general.required");
        assertInvalid(call(key, "POST", path + "/activate", "{}"), "version general.required");
    }

    @ParameterizedTest
    @CsvSource({
        "PUT, /details",
        "PUT, /email",
        "PUT, /phone",
        "PUT, /address",
        "POST, /deactivate",
        "POST, /activate"
    })
    void staleVersionAndUnknownSupplier(String method, String operation) throws Exception {
        var id = created(light());
        // Activating changes something only in an inactive supplier.
        ADMIN.sql("update app.suppliers set active = ?")
                .param(!operation.equals("/activate"))
                .update();
        var other =
                supplier("Licht", "DE", "123456789")
                        .put("version", 7)
                        .put("email", "inny@example.com")
                        .put("phone", "1");
        other.set("address", address("Krótka 2", "80-001", "Gdańsk", "PL"));
        var body = other.toString();

        assertRefused(call(key, method, path(id) + operation, body), 409, "general.stale_version");
        assertRefused(
                call(key, method, path(UUID.randomUUID()) + operation, body),
                404,
                "general.not_found");
        assertThat(ADMIN.sql("select version from app.suppliers").query(Long.class).single())
                .isEqualTo(1);
    }

    private static String lastChange(UUID id) {
        return ADMIN.sql(
                        "select changes::text from audit.change_log"
                                + " where row_id = ? order by id desc limit 1")
                .param(id)
                .query(String.class)
                .single();
    }
}
