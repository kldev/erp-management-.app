package erp.purchasing;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SupplierReadIT extends SuppliersSupport {

    @ParameterizedTest
    @CsvSource(
            nullValues = "-",
            value = {
                "-,                'Hellas,Lampy,Łuk,Meble'",
                "łuk,              Łuk",
                "HELLAS@,          Hellas",
                "456-32,           Lampy",
                "PL 123-456-32-18, Lampy",
                "el987,            Hellas",
                "' - ',            -",
                "%,                -",
            })
    void searchesInTheNameTheEmailAndTheTaxNumber(String search, String names) throws Exception {
        created(supplier("Meble", "DE", "111111111"));
        created(supplier("Łuk", "DE", "222222222"));
        created(supplier("Lampy", "PL", "1234563218"));
        created(supplier("Hellas", "GR", "987654321").put("email", "hellas@example.com"));

        var query =
                search == null
                        ? ""
                        : "?search=" + URLEncoder.encode(search, StandardCharsets.UTF_8);
        assertThat(names(query)).containsExactly(names == null ? new String[0] : names.split(","));
    }

    @Test
    void filtersByStatus() throws Exception {
        created(light());
        var old = created(supplier("Licht", "DE", "123456789"));
        call(key, "POST", path(old) + "/deactivate", "{\"version\":1}");

        assertThat(names("?active=true")).containsExactly("Światło");
        assertThat(names("?active=false")).containsExactly("Licht");
        assertThat(names("?active=false&search=wia")).isEmpty();
    }

    @Test
    void listsInPartsAndRefusesWrongParameters() throws Exception {
        created(light());
        created(supplier("Licht", "DE", "123456789"));

        var first = json(call(key, "GET", SUPPLIERS + "?size=1"));
        assertThat(first.get("items").size()).isEqualTo(1);
        assertThat(first.get("hasMore").asBoolean()).isTrue();
        assertThat(json(call(key, "GET", SUPPLIERS + "?size=1&page=1")).get("hasMore").asBoolean())
                .isFalse();

        assertInvalid(
                call(key, "GET", SUPPLIERS + "?page=-1&size=101"),
                "page general.out_of_range",
                "size general.out_of_range");
        assertInvalid(
                call(key, "GET", SUPPLIERS + "?search=" + "a".repeat(201)),
                "search general.too_long");
        assertRefused(call(key, "GET", path(UUID.randomUUID())), 404, "general.not_found");
    }

    /** The warehouse and finance see purchases, but not the data of suppliers. */
    @Test
    void onlyABuyerMaySeeAndChangeSuppliers() throws Exception {
        var path = path(created(light()));
        addAccount("olga@example.com", "warehouse");
        addAccount("ewa@example.com", "finance");
        var body = light().put("version", 1).toString();

        for (var person : List.of(signIn("olga@example.com"), signIn("ewa@example.com"))) {
            assertNobodyEnters(person, path, body, 403, "general.not_allowed");
        }
        assertNobodyEnters(null, path, body, 401, "general.not_signed_in");
    }

    private void assertNobodyEnters(
            String person, String path, String body, int status, String code) throws Exception {
        assertRefused(call(person, "GET", SUPPLIERS), status, code);
        assertRefused(call(person, "GET", path), status, code);
        assertRefused(call(person, "POST", SUPPLIERS, body), status, code);
        for (var part : List.of("/details", "/email", "/phone", "/address")) {
            assertRefused(call(person, "PUT", path + part, body), status, code);
        }
        for (var move : List.of("/deactivate", "/activate")) {
            assertRefused(call(person, "POST", path + move, body), status, code);
        }
    }

    private List<String> names(String query) throws Exception {
        var response = call(key, "GET", SUPPLIERS + query);
        assertThat(response.statusCode()).isEqualTo(200);
        return json(response)
                .get("items")
                .valueStream()
                .map(supplier -> supplier.get("name").asString())
                .toList();
    }
}
