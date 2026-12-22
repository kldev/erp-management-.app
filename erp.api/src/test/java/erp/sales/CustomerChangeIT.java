package erp.sales;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.node.ObjectNode;

class CustomerChangeIT extends CustomersSupport {

    @Test
    void changesEverythingAndLeavesATrace() throws Exception {
        var customer = created(company());
        var changed =
                person("Jan Nowak")
                        .put("version", 1)
                        .put("email", "jan@example.com")
                        .put("phone", "12 345");
        changed.set("address", address("Unter den Linden 1", "10117", "Berlin", "DE"));

        assertVersion(call(key, "PUT", path(customer), changed.toString()), 2);

        var shown = json(call(key, "GET", path(customer)));
        for (var field : List.of("kind", "name", "taxNumber", "email", "phone", "address")) {
            assertThat(shown.get(field)).as(field).isEqualTo(changed.get(field));
        }
        assertThat(lastChange(customer))
                .contains("\"tax_number\": {\"new\": null, \"old\": \"1234563218\"}");
    }

    @Test
    void repeatedChangeWritesNothing() throws Exception {
        var customer = created(company());
        var same = company().put("version", 1);
        same.set("taxNumber", taxNumber("PL", "PL1234563218"));

        assertVersion(call(key, "PUT", path(customer), same.toString()), 1);
        assertVersion(call(key, "PUT", path(customer), same.put("name", "Biuro").toString()), 2);
        assertVersion(call(key, "PUT", path(customer), same.toString()), 2);
    }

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
                    address | {"street":"Długa 1","postalCode":"80-001","city":"Gdańsk","country":"PL"} | {"city": {"new": "Gdańsk", "old": "Kraków"}, "postal_code": {"new": "80-001", "old": "30-001"}}
                    """)
    void changesOnePart(String part, String value, String change) throws Exception {
        var customer = created(company());
        var before = (ObjectNode) json(call(key, "GET", path(customer)));
        var body = "{\"version\":1,\"%s\":%s}".formatted(part, value);

        assertVersion(call(key, "PUT", path(customer) + "/" + part, body), 2);
        // The same once more, with the version from before the change.
        assertVersion(call(key, "PUT", path(customer) + "/" + part, body), 2);

        var after = (ObjectNode) json(call(key, "GET", path(customer)));
        if (part.equals("address")) {
            assertThat(after.get(part)).isEqualTo(JSON.readTree(value));
        } else {
            assertThat(after.get(part).asString())
                    .isEqualTo(value.equals("null") ? "" : value.replace("\"", ""));
        }
        assertThat(after.without(List.of(part, "version")))
                .isEqualTo(before.without(List.of(part, "version")));
        assertThat(lastChange(customer)).isEqualTo(change);
        assertThat(
                        ADMIN.sql(
                                        "select actor_id from audit.change_log where operation = 'update'")
                                .query(UUID.class)
                                .single())
                .isEqualTo(piotr);
    }

    /** A person and back, with everything else as it was. */
    @Test
    void changesWhoTheCustomerIs() throws Exception {
        var customer = created(company());
        var before = (ObjectNode) json(call(key, "GET", path(customer)));
        var person =
                "{\"version\":1,\"kind\":\"person\",\"name\":\" Jan Nowak \",\"taxNumber\":null}";

        assertVersion(call(key, "PUT", path(customer) + "/details", person), 2);
        // The same once more, with the version from before the change.
        assertVersion(call(key, "PUT", path(customer) + "/details", person), 2);

        var after = (ObjectNode) json(call(key, "GET", path(customer)));
        assertThat(after.get("kind").asString()).isEqualTo("person");
        assertThat(after.get("name").asString()).isEqualTo("Jan Nowak");
        assertThat(after.get("taxNumber").isNull()).isTrue();
        var changed = List.of("kind", "name", "taxNumber", "version");
        assertThat(after.without(changed)).isEqualTo(before.deepCopy().without(changed));
        assertThat(lastChange(customer))
                .isEqualTo(
                        """
                        {"kind": {"new": "person", "old": "company"}, \
                        "name": {"new": "Jan Nowak", "old": "Biuro Plus"}, \
                        "tax_number": {"new": null, "old": "1234563218"}, \
                        "tax_country": {"new": null, "old": "PL"}}\
                        """);

        var company =
                """
                {"version":2,"kind":"company","name":"Biuro Plus",
                 "taxNumber":{"country":"PL","number":"PL 123-456-32-18"}}\
                """;
        assertVersion(call(key, "PUT", path(customer) + "/details", company), 3);
        assertThat(((ObjectNode) json(call(key, "GET", path(customer)))).without("version"))
                .isEqualTo(before.without("version"));
    }

    @Test
    void aWrongPartIsRefused() throws Exception {
        var path = path(created(company()));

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
                        "{\"address\":{\"street\":\"Długa 1\",\"postalCode\":\"30001\",\"country\":\"PL\"}}"),
                "version general.required",
                "address.postalCode general.invalid_format",
                "address.city general.required");
    }

    @Test
    void deactivatesAndActivates() throws Exception {
        var path = path(created(company()));

        assertVersion(call(key, "POST", path + "/activate", "{\"version\":1}"), 1);
        assertVersion(call(key, "POST", path + "/deactivate", "{\"version\":1}"), 2);
        assertVersion(call(key, "POST", path + "/deactivate", "{\"version\":1}"), 2);
        assertVersion(call(key, "POST", path + "/activate", "{\"version\":2}"), 3);
        assertInvalid(call(key, "POST", path + "/deactivate", "{}"), "version general.required");
        assertInvalid(call(key, "POST", path + "/activate", "{}"), "version general.required");
        assertInvalid(call(key, "PUT", path, company().toString()), "version general.required");
    }

    @ParameterizedTest
    @CsvSource({
        "PUT, ''",
        "PUT, /details",
        "PUT, /email",
        "PUT, /phone",
        "PUT, /address",
        "POST, /deactivate",
        "POST, /activate"
    })
    void staleVersionAndUnknownCustomer(String method, String operation) throws Exception {
        var id = created(company());
        // Activating changes something only in an inactive customer.
        ADMIN.sql("update app.customers set active = ?")
                .param(!operation.equals("/activate"))
                .update();
        var other =
                company()
                        .put("version", 7)
                        .put("name", "Biuro Minus")
                        .put("email", "inny@example.com")
                        .put("phone", "1");
        other.set("address", address("Krótka 2", "80-001", "Gdańsk", "PL"));
        var body = other.toString();

        assertRefused(call(key, method, path(id) + operation, body), 409, "general.stale_version");
        assertRefused(
                call(key, method, path(UUID.randomUUID()) + operation, body),
                404,
                "general.not_found");
        assertThat(ADMIN.sql("select version from app.customers").query(Long.class).single())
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
