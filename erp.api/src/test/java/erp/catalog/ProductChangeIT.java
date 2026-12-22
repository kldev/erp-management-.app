package erp.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ProductChangeIT extends ProductsSupport {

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

    private void deactivateCategory(UUID id) throws Exception {
        assertVersion(
                call(key, "POST", "/api/categories/" + id + "/deactivate", "{\"version\":1}"), 2);
    }
}
