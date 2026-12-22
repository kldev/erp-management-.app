package erp.sales;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CustomerReadIT extends CustomersSupport {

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

    private List<String> names(String query) throws Exception {
        var response = call(key, "GET", "/api/customers" + query);
        assertThat(response.statusCode()).isEqualTo(200);
        return json(response)
                .get("items")
                .valueStream()
                .map(c -> c.get("name").asString())
                .toList();
    }
}
