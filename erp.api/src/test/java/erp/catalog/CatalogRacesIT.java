package erp.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.ApiSupport;
import erp.testing.Concurrently;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;

class CatalogRacesIT extends ApiSupport {

    private String olga;
    private String adam;

    @BeforeEach
    void twoPeople() throws Exception {
        addAccount("olga@example.com", "warehouse");
        addAccount("adam@example.com", "administrator");
        olga = signIn("olga@example.com");
        adam = signIn("adam@example.com");
    }

    @RepeatedTest(5)
    void twoPeopleAddTheSameCategory() throws Exception {
        var responses =
                together(
                        () -> call(olga, "POST", "/api/categories", "{\"name\":\"Łóżka\"}"),
                        () -> call(adam, "POST", "/api/categories", "{\"name\":\"ŁÓŻKA\"}"));

        assertOneWon(responses, 201, "category.name_taken");
        assertThat(json(call(olga, "GET", "/api/categories")).size()).isEqualTo(1);
    }

    @RepeatedTest(5)
    void twoPeopleRenameTheSameCategory() throws Exception {
        var created = call(olga, "POST", "/api/categories", "{\"name\":\"Lampy\"}");
        var path = "/api/categories/" + json(created).get("id").asString();

        var responses =
                together(
                        () -> call(olga, "PUT", path, "{\"version\":1,\"name\":\"Lampki\"}"),
                        () -> call(adam, "PUT", path, "{\"version\":1,\"name\":\"Światło\"}"));

        assertOneWon(responses, 200, "general.stale_version");
    }

    @RepeatedTest(5)
    void twoPeopleAddTheSameSku() throws Exception {
        var category = createCategory();

        var responses =
                together(
                        () ->
                                call(
                                        olga,
                                        "POST",
                                        "/api/products",
                                        product("LMP-001", category, "1")),
                        () ->
                                call(
                                        adam,
                                        "POST",
                                        "/api/products",
                                        product("lmp-001", category, "2")));

        assertOneWon(responses, 201, "product.sku_taken");
        assertThat(json(call(olga, "GET", "/api/products")).get("items").size()).isEqualTo(1);
    }

    @RepeatedTest(5)
    void twoPeopleChangeThePriceFromTheSameVersion() throws Exception {
        var category = createCategory();
        var created = call(olga, "POST", "/api/products", product("LMP-001", category, "129.99"));
        var path = "/api/products/" + json(created).get("id").asString();

        var responses =
                together(
                        () -> call(olga, "PUT", path, product("LMP-001", category, "139.99")),
                        () -> call(adam, "PUT", path, product("LMP-001", category, "149.99")));

        assertOneWon(responses, 200, "general.stale_version");
        assertThat(json(call(olga, "GET", path)).get("version").asLong()).isEqualTo(2);
    }

    private String createCategory() throws Exception {
        var created = call(olga, "POST", "/api/categories", "{\"name\":\"Lampy\"}");
        return json(created).get("id").asString();
    }

    /** The version matters only for a change. */
    private static String product(String sku, String category, String price) {
        return """
        {"version":1,"sku":"%s","name":"Lampa biurkowa","description":"","categoryId":"%s",
         "price":{"amount":"%s","currency":"PLN"},"cost":{"amount":"80.00","currency":"PLN"},
         "vatCategory":"standard","lowStockThreshold":20}\
        """
                .formatted(sku, category, price);
    }

    private static List<HttpResponse<String>> together(
            Callable<HttpResponse<String>> first, Callable<HttpResponse<String>> second)
            throws Exception {
        return Concurrently.run(List.of(first, second));
    }

    private static void assertOneWon(
            List<HttpResponse<String>> responses, int success, String refusal) {
        assertThat(responses)
                .extracting(HttpResponse::statusCode)
                .containsExactlyInAnyOrder(success, 409);
        assertThat(responses)
                .filteredOn(response -> response.statusCode() == 409)
                .allSatisfy(response -> assertRefused(response, 409, refusal));
    }
}
