package erp.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.ApiSupport;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.node.ObjectNode;

/** A warehouse keeper with a category, and requests that create products. */
abstract class ProductsSupport extends ApiSupport {

    UUID olga;
    String key;
    UUID lamps;

    @BeforeEach
    void warehouseKeeperAndACategory() throws Exception {
        olga = addAccount("olga@example.com", "warehouse");
        key = signIn("olga@example.com");
        lamps = createCategory("Lampy");
    }

    ObjectNode lamp() {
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

    static ObjectNode money(String amount, String currency) {
        return JSON.createObjectNode().put("amount", amount).put("currency", currency);
    }

    UUID create(String sku) throws Exception {
        return create(sku, "Lampa biurkowa");
    }

    UUID create(String sku, String name) throws Exception {
        return created("/api/products", lamp().put("sku", sku).put("name", name).toString());
    }

    UUID createCategory(String name) throws Exception {
        return created("/api/categories", "{\"name\":\"" + name + "\"}");
    }

    UUID created(String path, String body) throws Exception {
        var response = call(key, "POST", path, body);
        assertThat(response.statusCode()).isEqualTo(201);
        return UUID.fromString(json(response).get("id").asString());
    }

    static String path(UUID id) {
        return "/api/products/" + id;
    }
}
