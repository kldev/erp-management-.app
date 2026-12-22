package erp.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ProductReadIT extends ProductsSupport {

    @ParameterizedTest
    @CsvSource(
            nullValues = "-",
            value = {
                "-,        'Krzesło,Lampa 50%,Łóżko'",
                "lmp,      Lampa 50%",
                "ŁÓŻ,      Łóżko",
                "%,        Lampa 50%",
                "_,        Krzesło",
                "\\,       -",
                "' lampa ', Lampa 50%",
            })
    void searchesInTheSkuAndTheName(String search, String names) throws Exception {
        create("LMP-001", "Lampa 50%");
        create("KRZ_001", "Krzesło");
        create("BED-001", "Łóżko");

        var query =
                search == null
                        ? ""
                        : "?search=" + URLEncoder.encode(search, StandardCharsets.UTF_8);
        assertThat(names(query)).containsExactly(names == null ? new String[0] : names.split(","));
    }

    @Test
    void filtersByCategoryAndStatus() throws Exception {
        var chairs = createCategory("Krzesła");
        create("LMP-001", "Lampa");
        var old = create("LMP-002", "Stara lampa");
        call(key, "POST", path(old) + "/deactivate", "{\"version\":1}");
        call(
                key,
                "POST",
                "/api/products",
                lamp().put("sku", "KRZ-001")
                        .put("name", "Krzesło")
                        .put("categoryId", chairs.toString())
                        .toString());

        assertThat(names("?categoryId=" + lamps)).containsExactly("Lampa", "Stara lampa");
        assertThat(names("?active=true")).containsExactly("Krzesło", "Lampa");
        assertThat(names("?active=false")).containsExactly("Stara lampa");
        assertThat(names("?active=true&search=lmp&categoryId=" + lamps)).containsExactly("Lampa");
        assertThat(names("?categoryId=" + UUID.randomUUID())).isEmpty();
    }

    @Test
    void showsTheStockAndFindsWhatIsRunningOut() throws Exception {
        var lamp = create("LMP-001", "Lampa");
        var bulb = create("LMP-002", "Żarówka");
        create("LMP-003", "Abażur");
        adjustStock(lamp, 21);
        adjustStock(bulb, 20);
        call(key, "POST", path(bulb) + "/deactivate", "{\"version\":1}");

        assertThat(call(key, "GET", path(lamp)).body()).contains("\"stock\":21,\"lowStock\":false");
        assertThat(call(key, "GET", path(bulb)).body()).contains("\"stock\":20,\"lowStock\":true");
        assertThat(names("?lowStock=true")).containsExactly("Abażur", "Żarówka");
        assertThat(names("?lowStock=true&active=true")).containsExactly("Abażur");
        assertThat(names("?lowStock=false")).containsExactly("Lampa");
    }

    @Test
    void listsInPartsAndRefusesWrongParameters() throws Exception {
        create("LMP-001", "A");
        create("LMP-002", "B");

        var first = json(call(key, "GET", "/api/products?size=1"));
        assertThat(first.get("items").size()).isEqualTo(1);
        assertThat(first.get("hasMore").asBoolean()).isTrue();
        assertThat(json(call(key, "GET", "/api/products?size=1&page=1")).get("hasMore").asBoolean())
                .isFalse();

        assertInvalid(
                call(key, "GET", "/api/products?page=-1&size=101"),
                "page general.out_of_range",
                "size general.out_of_range");
        assertInvalid(
                call(key, "GET", "/api/products?active=maybe"), "active general.invalid_format");
        assertInvalid(
                call(key, "GET", "/api/products?categoryId=x"),
                "categoryId general.invalid_format");
        assertInvalid(
                call(key, "GET", "/api/products?search=" + "a".repeat(201)),
                "search general.too_long");
        assertRefused(call(key, "GET", path(UUID.randomUUID())), 404, "general.not_found");
    }

    @Test
    void salesOnlyReads() throws Exception {
        var path = path(create("LMP-001"));
        addAccount("piotr@example.com", "sales");
        var piotr = signIn("piotr@example.com");
        var body = lamp().put("version", 1).toString();

        assertThat(call(piotr, "GET", "/api/products").statusCode()).isEqualTo(200);
        assertThat(call(piotr, "GET", path).body()).contains("\"cost\":{\"amount\":\"80.00\"");
        assertRefused(call(piotr, "POST", "/api/products", body), 403, "general.not_allowed");
        assertRefused(call(piotr, "PUT", path, body), 403, "general.not_allowed");
        assertRefused(call(piotr, "POST", path + "/deactivate", body), 403, "general.not_allowed");
        assertRefused(call(piotr, "POST", path + "/activate", body), 403, "general.not_allowed");
        assertRefused(call(null, "GET", path), 401, "general.not_signed_in");
    }

    private void adjustStock(UUID product, int change) throws Exception {
        created(
                "/api/stock/" + product + "/adjustments",
                "{\"change\":%d,\"reason\":\"Count\"}".formatted(change));
    }

    private List<String> names(String query) throws Exception {
        var response = call(key, "GET", "/api/products" + query);
        assertThat(response.statusCode()).isEqualTo(200);
        return json(response)
                .get("items")
                .valueStream()
                .map(p -> p.get("name").asString())
                .toList();
    }
}
