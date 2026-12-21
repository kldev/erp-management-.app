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

class ProductIT extends AccountsSupport {

    private UUID olga;
    private String key;
    private UUID lamps;

    @BeforeEach
    void warehouseKeeperAndACategory() throws Exception {
        olga = addAccount("olga@example.com", "warehouse");
        key = signIn("olga@example.com");
        lamps = createCategory("Lampy");
    }

    @Test
    void createsAnActiveProduct() throws Exception {
        var response =
                call(
                        key,
                        "POST",
                        "/api/products",
                        lamp().put("description", "Metalowa\r\nCzarna").toString());

        assertThat(response.statusCode()).isEqualTo(201);
        var id = json(response).get("id").asString();
        assertThat(json(response).get("version").asLong()).isEqualTo(1);
        assertThat(response.headers().firstValue("Location")).contains("/api/products/" + id);
        assertThat(call(key, "GET", "/api/products/" + id).body())
                .isEqualTo(
                        """
                        {"id":"%s","sku":"LMP-001","name":"Lampa biurkowa",\
                        "description":"Metalowa\\nCzarna","categoryId":"%s",\
                        "categoryName":"Lampy","categoryActive":true,\
                        "price":{"amount":"129.99","currency":"PLN"},\
                        "cost":{"amount":"80.00","currency":"PLN"},"vatCategory":"standard",\
                        "lowStockThreshold":20,"stock":0,"lowStock":true,"active":true,"version":1}\
                        """
                                .formatted(id, lamps));
        assertThat(ADMIN.sql("select created_by from app.products").query(UUID.class).single())
                .isEqualTo(olga);
    }

    @Test
    void reportsAllErrorsAtOnce() throws Exception {
        assertInvalid(
                call(key, "POST", "/api/products", "{}"),
                "sku general.required",
                "name general.required",
                "categoryId general.required",
                "price general.required",
                "cost general.required",
                "vatCategory general.required",
                "lowStockThreshold general.required");

        var wrong =
                lamp().put("version", 1)
                        .put("sku", "LMP 001")
                        .put("name", "a".repeat(201))
                        .put("description", "a".repeat(2001))
                        .put("vatCategory", "luxury")
                        .put("lowStockThreshold", 1_000_001);
        wrong.set("price", money("129.990", "PLN"));
        wrong.set("cost", money("1", "EUR"));
        var errors =
                new String[] {
                    "sku general.invalid_format",
                    "name general.too_long",
                    "description general.too_long",
                    "price general.out_of_range",
                    "cost general.currency_not_supported",
                    "vatCategory tax.unknown_category",
                    "lowStockThreshold general.out_of_range"
                };
        assertInvalid(call(key, "POST", "/api/products", wrong.toString()), errors);
        assertInvalid(call(key, "PUT", path(create("LMP-001")), wrong.toString()), errors);
    }

    /** A fraction must not become a smaller whole number without a word. */
    @Test
    void valuesOfAWrongTypeAreRefused() throws Exception {
        assertInvalid(
                call(key, "POST", "/api/products", lamp().put("lowStockThreshold", 2.5).toString()),
                "lowStockThreshold general.invalid_format");
        assertInvalid(
                call(key, "POST", "/api/products", lamp().put("price", "129.99").toString()),
                "price general.invalid_format");
        assertInvalid(
                call(key, "POST", "/api/products", lamp().put("categoryId", "lamps").toString()),
                "categoryId general.invalid_format");
    }

    /** Also the SKU of an inactive product stays taken. */
    @Test
    void aTakenSkuIsRefusedRegardlessOfCase() throws Exception {
        var first = create("LMP-001");
        var second = create("LMP-002");
        call(key, "POST", path(first) + "/deactivate", "{\"version\":1}");

        assertRefused(
                call(key, "POST", "/api/products", lamp().put("sku", "lmp-001").toString()),
                409,
                "product.sku_taken");
        assertRefused(
                call(
                        key,
                        "PUT",
                        path(second),
                        lamp().put("version", 1).put("sku", "lmp-001").toString()),
                409,
                "product.sku_taken");
    }

    @Test
    void onlyAnActiveCategoryCanBeChosenButTheOldOneStays() throws Exception {
        var product = create("LMP-001");
        var chairs = createCategory("Krzesła");
        deactivateCategory(chairs);
        deactivateCategory(lamps);
        var change = lamp().put("version", 1).put("name", "Lampa stojąca");

        assertRefused(
                call(key, "POST", "/api/products", lamp().put("sku", "LMP-002").toString()),
                409,
                "product.category_inactive");
        assertRefused(
                call(
                        key,
                        "PUT",
                        path(product),
                        change.deepCopy().put("categoryId", chairs.toString()).toString()),
                409,
                "product.category_inactive");
        assertVersion(call(key, "PUT", path(product), change.toString()), 2);
        assertThat(call(key, "GET", path(product)).body()).contains("\"categoryActive\":false");
    }

    @Test
    void anUnknownCategoryIsAnErrorOfTheField() throws Exception {
        var unknown = lamp().put("version", 1).put("categoryId", UUID.randomUUID().toString());

        assertInvalid(
                call(key, "POST", "/api/products", unknown.toString()),
                "categoryId general.unknown_reference");
        assertInvalid(
                call(key, "PUT", path(create("LMP-001")), unknown.toString()),
                "categoryId general.unknown_reference");
    }

    @Test
    void changesEverythingAndLeavesATrace() throws Exception {
        var product = create("LMP-001");
        var chairs = createCategory("Krzesła");
        var changed =
                lamp().put("version", 1)
                        .put("sku", "KRZ-001")
                        .put("name", "Krzesło")
                        .put("description", "Drewniane")
                        .put("categoryId", chairs.toString())
                        .put("vatCategory", "reduced")
                        .put("lowStockThreshold", 0);
        changed.set("price", money("9999999.99", "PLN"));
        changed.set("cost", money("0", "PLN"));

        assertVersion(call(key, "PUT", path(product), changed.toString()), 2);

        var shown = json(call(key, "GET", path(product)));
        assertThat(shown.get("price").get("amount").asString()).isEqualTo("9999999.99");
        assertThat(shown.get("cost").get("amount").asString()).isEqualTo("0.00");
        for (var field :
                new String[] {
                    "sku", "name", "description", "categoryId", "vatCategory", "lowStockThreshold"
                }) {
            assertThat(shown.get(field)).as(field).isEqualTo(changed.get(field));
        }
        assertThat(
                        ADMIN.sql(
                                        "select actor_id from audit.change_log where row_id = ?"
                                                + " and changes -> 'price' ->> 'old' = '129.99'"
                                                + " and changes -> 'price' ->> 'new' = '9999999.99'")
                                .param(product)
                                .query(UUID.class)
                                .single())
                .isEqualTo(olga);
    }

    /** The same amount written in another way is not a change. */
    @Test
    void repeatedChangeWritesNothing() throws Exception {
        var product = create("LMP-001");
        var same = lamp().put("version", 1);
        same.set("cost", money("80", "PLN"));

        assertVersion(call(key, "PUT", path(product), same.toString()), 1);
        assertVersion(call(key, "PUT", path(product), same.put("name", "Lampa").toString()), 2);
        assertVersion(call(key, "PUT", path(product), same.toString()), 2);
    }

    @Test
    void deactivatesAndActivatesAlsoInAnInactiveCategory() throws Exception {
        var path = path(create("LMP-001"));
        deactivateCategory(lamps);

        assertVersion(call(key, "POST", path + "/activate", "{\"version\":1}"), 1);
        assertVersion(call(key, "POST", path + "/deactivate", "{\"version\":1}"), 2);
        assertVersion(call(key, "POST", path + "/deactivate", "{\"version\":1}"), 2);
        assertVersion(call(key, "POST", path + "/activate", "{\"version\":2}"), 3);
        assertInvalid(call(key, "POST", path + "/deactivate", "{}"), "version general.required");
        assertInvalid(call(key, "POST", path + "/activate", "{}"), "version general.required");
        assertInvalid(call(key, "PUT", path, lamp().toString()), "version general.required");
    }

    @ParameterizedTest
    @CsvSource({"PUT, ''", "POST, /deactivate", "POST, /activate"})
    void staleVersionAndUnknownProduct(String method, String operation) throws Exception {
        var id = create("LMP-001");
        // Activating changes something only in an inactive product.
        ADMIN.sql("update app.products set active = ?")
                .param(!operation.equals("/activate"))
                .update();
        var body = lamp().put("version", 7).put("name", "Inna").toString();

        assertRefused(call(key, method, path(id) + operation, body), 409, "general.stale_version");
        assertRefused(
                call(key, method, path(UUID.randomUUID()) + operation, body),
                404,
                "general.not_found");
        assertThat(ADMIN.sql("select version from app.products").query(Long.class).single())
                .isEqualTo(1);
    }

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

    private ObjectNode lamp() {
        var body =
                JSON.createObjectNode()
                        .put("sku", "LMP-001")
                        .put("name", "Lampa biurkowa")
                        .put("description", "")
                        .put("categoryId", lamps.toString())
                        .put("vatCategory", "standard")
                        .put("lowStockThreshold", 20);
        body.set("price", money("129.99", "PLN"));
        body.set("cost", money("80.00", "PLN"));
        return body;
    }

    private static ObjectNode money(String amount, String currency) {
        return JSON.createObjectNode().put("amount", amount).put("currency", currency);
    }

    private UUID create(String sku) throws Exception {
        return create(sku, "Lampa biurkowa");
    }

    private UUID create(String sku, String name) throws Exception {
        return created("/api/products", lamp().put("sku", sku).put("name", name).toString());
    }

    private UUID createCategory(String name) throws Exception {
        return created("/api/categories", "{\"name\":\"" + name + "\"}");
    }

    private UUID created(String path, String body) throws Exception {
        var response = call(key, "POST", path, body);
        assertThat(response.statusCode()).isEqualTo(201);
        return UUID.fromString(json(response).get("id").asString());
    }

    private void adjustStock(UUID product, int change) throws Exception {
        created(
                "/api/stock/" + product + "/adjustments",
                "{\"change\":%d,\"reason\":\"Count\"}".formatted(change));
    }

    private void deactivateCategory(UUID id) throws Exception {
        assertVersion(
                call(key, "POST", "/api/categories/" + id + "/deactivate", "{\"version\":1}"), 2);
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

    private static String path(UUID id) {
        return "/api/products/" + id;
    }
}
