package erp;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.node.ObjectNode;

class CustomerIT extends AccountsSupport {

    private UUID piotr;
    private String key;

    @BeforeEach
    void salesperson() throws Exception {
        piotr = addAccount("piotr@example.com", "sales");
        key = signIn("piotr@example.com");
    }

    @Test
    void createsAnActiveCompany() throws Exception {
        var response = call(key, "POST", "/api/customers", company().toString());

        assertThat(response.statusCode()).isEqualTo(201);
        var id = json(response).get("id").asString();
        assertThat(json(response).get("version").asLong()).isEqualTo(1);
        assertThat(response.headers().firstValue("Location")).contains("/api/customers/" + id);
        assertThat(call(key, "GET", "/api/customers/" + id).body())
                .isEqualTo(
                        """
                        {"id":"%s","kind":"company","name":"Biuro Plus",\
                        "taxNumber":{"country":"PL","number":"1234563218"},\
                        "email":"biuro@example.com","phone":"+48 123 456 789",\
                        "address":{"street":"Długa 1","postalCode":"30-001","city":"Kraków",\
                        "country":"PL"},"active":true,"version":1}\
                        """
                                .formatted(id));
        assertThat(ADMIN.sql("select created_by from app.customers").query(UUID.class).single())
                .isEqualTo(piotr);
    }

    @Test
    void createsAPersonWithoutATaxNumberAndAContact() throws Exception {
        var person = person("Jan Nowak").put("email", "").putNull("phone");

        var shown = json(call(key, "GET", path(created(person))));

        assertThat(shown.get("taxNumber").isNull()).isTrue();
        assertThat(shown.get("email").asString()).isEmpty();
        assertThat(shown.get("phone").asString()).isEmpty();
    }

    @Test
    void reportsAllErrorsAtOnce() throws Exception {
        assertInvalid(
                call(key, "POST", "/api/customers", "{}"),
                "kind general.required",
                "name general.required",
                "address.street general.required",
                "address.postalCode general.required",
                "address.city general.required",
                "address.country general.required");

        var wrong =
                company()
                        .put("version", 1)
                        .put("name", "a".repeat(201))
                        .put("email", "biuro")
                        .put("phone", "ext. 6");
        wrong.set("taxNumber", taxNumber("PL", "1234563217"));
        wrong.set("address", address("Długa 1", "30001", "Kraków", "XX"));
        var errors =
                new String[] {
                    "name general.too_long",
                    "taxNumber.number general.invalid_tax_number",
                    "email general.invalid_format",
                    "phone general.invalid_format",
                    "address.country general.unknown_country"
                };
        assertInvalid(call(key, "POST", "/api/customers", wrong.toString()), errors);
        var customer = path(created(company()));
        assertInvalid(call(key, "PUT", customer, wrong.toString()), errors);
        assertInvalid(
                call(key, "PUT", customer + "/details", wrong.toString()),
                "name general.too_long",
                "taxNumber.number general.invalid_tax_number");
        assertInvalid(
                call(key, "PUT", customer + "/details", "{}"),
                "version general.required",
                "kind general.required",
                "name general.required");
    }

    @Test
    void theTaxNumberDependsOnTheKind() throws Exception {
        var companyWithout = company().putNull("taxNumber");
        var personWith = company().put("kind", "person");

        assertInvalid(
                call(key, "POST", "/api/customers", companyWithout.toString()),
                "taxNumber.number customer.tax_number_required");
        assertInvalid(
                call(key, "POST", "/api/customers", personWith.toString()),
                "taxNumber.number customer.tax_number_not_allowed");

        var details = path(created(company())) + "/details";
        assertInvalid(
                call(key, "PUT", details, companyWithout.put("version", 1).toString()),
                "taxNumber.number customer.tax_number_required");
        assertInvalid(
                call(key, "PUT", details, personWith.put("version", 1).toString()),
                "taxNumber.number customer.tax_number_not_allowed");
        personWith.set("taxNumber", taxNumber("XX", "1"));
        assertInvalid(
                call(key, "PUT", details, personWith.put("kind", "company").toString()),
                "taxNumber.country general.unknown_country");
    }

    /** Also the number of an inactive customer stays taken, however it is typed. */
    @Test
    void aTakenTaxNumberIsRefused() throws Exception {
        var first = created(company());
        var second = created(person("Jan Nowak"));
        call(key, "POST", path(first) + "/deactivate", "{\"version\":1}");
        var same = company().put("version", 1).put("name", "Biuro Minus");
        same.set("taxNumber", taxNumber("PL", "PL 123-456-32-18"));

        assertRefused(
                call(key, "POST", "/api/customers", same.toString()),
                409,
                "customer.tax_number_taken");
        for (var operation : List.of("", "/details")) {
            assertRefused(
                    call(key, "PUT", path(second) + operation, same.toString()),
                    409,
                    "customer.tax_number_taken");
        }
    }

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

    @ParameterizedTest
    @CsvSource(
            nullValues = "-",
            value = {
                "-,               'Biuro Plus,Hellas,Łukasz Żak'",
                "biuro,           Biuro Plus",
                "ŻAK,             Łukasz Żak",
                "lukasz@,         Łukasz Żak",
                "456-32,          Biuro Plus",
                "PL 123-456-32-18, Biuro Plus",
                "el987,           Hellas",
                "987.654,         Hellas",
                "' - ',           -",
                "%,               -",
            })
    void searchesInTheNameTheEmailAndTheTaxNumber(String search, String names) throws Exception {
        created(company());
        created(person("Łukasz Żak").put("email", "lukasz@example.com"));
        var greek = company().put("name", "Hellas").put("email", "");
        greek.set("taxNumber", taxNumber("GR", "987654321"));
        created(greek);

        var query =
                search == null
                        ? ""
                        : "?search=" + URLEncoder.encode(search, StandardCharsets.UTF_8);
        assertThat(names(query)).containsExactly(names == null ? new String[0] : names.split(","));
    }

    @Test
    void filtersByKindAndStatus() throws Exception {
        created(company());
        created(person("Anna"));
        var old = created(person("Barbara"));
        call(key, "POST", path(old) + "/deactivate", "{\"version\":1}");

        assertThat(names("?kind=person")).containsExactly("Anna", "Barbara");
        assertThat(names("?kind=company")).containsExactly("Biuro Plus");
        assertThat(names("?active=true")).containsExactly("Anna", "Biuro Plus");
        assertThat(names("?active=false")).containsExactly("Barbara");
        assertThat(names("?active=true&kind=person&search=a")).containsExactly("Anna");
    }

    @Test
    void listsInPartsAndRefusesWrongParameters() throws Exception {
        created(person("A"));
        created(person("B"));

        var first = json(call(key, "GET", "/api/customers?size=1"));
        assertThat(first.get("items").size()).isEqualTo(1);
        assertThat(first.get("hasMore").asBoolean()).isTrue();
        assertThat(
                        json(call(key, "GET", "/api/customers?size=1&page=1"))
                                .get("hasMore")
                                .asBoolean())
                .isFalse();

        assertInvalid(
                call(key, "GET", "/api/customers?page=-1&size=101"),
                "page general.out_of_range",
                "size general.out_of_range");
        assertInvalid(
                call(key, "GET", "/api/customers?kind=shop&search=" + "a".repeat(201)),
                "search general.too_long",
                "kind general.invalid_format");
        assertRefused(call(key, "GET", path(UUID.randomUUID())), 404, "general.not_found");
    }

    @Test
    void financeOnlyReadsAndTheWarehouseSeesNothing() throws Exception {
        var path = path(created(company()));
        addAccount("ewa@example.com", "finance");
        addAccount("olga@example.com", "warehouse");
        var ewa = signIn("ewa@example.com");
        var olga = signIn("olga@example.com");
        var body = company().put("version", 1).toString();

        assertThat(call(ewa, "GET", "/api/customers").statusCode()).isEqualTo(200);
        assertThat(call(ewa, "GET", path).statusCode()).isEqualTo(200);
        assertRefused(call(olga, "GET", "/api/customers"), 403, "general.not_allowed");
        assertRefused(call(olga, "GET", path), 403, "general.not_allowed");
        for (var person : List.of(ewa, olga)) {
            assertRefused(call(person, "POST", "/api/customers", body), 403, "general.not_allowed");
            for (var part : List.of("", "/details", "/email", "/phone", "/address")) {
                assertRefused(call(person, "PUT", path + part, body), 403, "general.not_allowed");
            }
            for (var status : List.of("/deactivate", "/activate")) {
                assertRefused(
                        call(person, "POST", path + status, body), 403, "general.not_allowed");
            }
        }
        assertRefused(call(null, "GET", path), 401, "general.not_signed_in");
        for (var part : List.of("/details", "/email")) {
            assertRefused(call(null, "PUT", path + part, body), 401, "general.not_signed_in");
        }
    }

    private static ObjectNode company() {
        var body = customer("company", "Biuro Plus").put("email", "biuro@example.com");
        body.set("taxNumber", taxNumber("PL", "123-456-32-18"));
        return body;
    }

    private static ObjectNode person(String name) {
        return customer("person", name).put("email", "").putNull("taxNumber");
    }

    private static ObjectNode customer(String kind, String name) {
        var body =
                JSON.createObjectNode()
                        .put("kind", kind)
                        .put("name", name)
                        .put("phone", "+48 123 456 789");
        body.set("address", address("Długa 1", "30-001", "Kraków", "PL"));
        return body;
    }

    private static ObjectNode taxNumber(String country, String number) {
        return JSON.createObjectNode().put("country", country).put("number", number);
    }

    private static ObjectNode address(
            String street, String postalCode, String city, String country) {
        return JSON.createObjectNode()
                .put("street", street)
                .put("postalCode", postalCode)
                .put("city", city)
                .put("country", country);
    }

    private UUID created(ObjectNode body) throws Exception {
        var response = call(key, "POST", "/api/customers", body.toString());
        assertThat(response.statusCode()).isEqualTo(201);
        return UUID.fromString(json(response).get("id").asString());
    }

    private static String lastChange(UUID id) {
        return ADMIN.sql(
                        "select changes::text from audit.change_log"
                                + " where row_id = ? order by id desc limit 1")
                .param(id)
                .query(String.class)
                .single();
    }

    private List<String> names(String query) throws Exception {
        var response = call(key, "GET", "/api/customers" + query);
        assertThat(response.statusCode()).isEqualTo(200);
        return json(response)
                .get("items")
                .valueStream()
                .map(c -> c.get("name").asString())
                .toList();
    }

    private static String path(UUID id) {
        return "/api/customers/" + id;
    }
}
