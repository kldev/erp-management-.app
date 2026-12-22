package erp.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProductCreateIT extends ProductsSupport {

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
    void anUnknownCategoryIsAnErrorOfTheField() throws Exception {
        var unknown = lamp().put("version", 1).put("categoryId", UUID.randomUUID().toString());

        assertInvalid(
                call(key, "POST", "/api/products", unknown.toString()),
                "categoryId general.unknown_reference");
        assertInvalid(
                call(key, "PUT", path(create("LMP-001")), unknown.toString()),
                "categoryId general.unknown_reference");
    }
}
