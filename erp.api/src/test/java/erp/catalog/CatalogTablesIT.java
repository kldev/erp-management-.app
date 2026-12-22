package erp.catalog;

import static erp.catalog.CatalogRows.addCategory;
import static erp.catalog.CatalogRows.addProduct;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.testing.DatabaseSupport;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

/** What the catalog expects from the database itself, without the application in between. */
class CatalogTablesIT extends DatabaseSupport {

    record Change(String operation, String changes) {}

    @Autowired EntityManager entities;

    @Test
    void namesDifferingOnlyInCaseAreTheSameAlsoWithPolishLetters() {
        var category = addCategory("Łódki ŻĄĆĘŃŚŹÓ");
        assertThatThrownBy(() -> addCategory("łódki żąćęńśźó"))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("ux_category_name");

        addProduct("LMP-001", "Lampa", category);
        assertThatThrownBy(() -> addProduct("lmp-001", "Inna lampa", category))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("ux_product_sku");
    }

    @Test
    void viewsSortNamesInPolishOrder() {
        var names = List.of("Cyna", "Ćma", "Lampa", "LED tape", "Lustro", "Ławka", "Łódź", "Mata");
        for (var name : names.reversed()) {
            addProduct("SKU-" + names.indexOf(name), name, addCategory(name));
        }

        for (var row : List.of("CategoryListRow", "ProductListRow")) {
            assertThat(
                            entities.createQuery(
                                            "select r.name from " + row + " r order by r.name",
                                            String.class)
                                    .getResultList())
                    .isEqualTo(names);
        }
    }

    /** The index must have the order of the view, or it stops working without a word. */
    @Test
    void aPageOfProductsDoesNotSortTheWholeCatalog() {
        addProduct("LMP", "Lampa", addCategory("Lampy"));
        ADMIN.sql(
                        """
                        insert into app.products (id, sku, name, description, category_id, price, price_currency,
                                                  cost, cost_currency, vat_category, low_stock_threshold, created_by)
                        select gen_random_uuid(), sku || number, name || number, description, category_id, price,
                               price_currency, cost, cost_currency, vat_category, low_stock_threshold, created_by
                        from app.products, generate_series(1, 2000) number
                        """)
                .update();
        ADMIN.sql("analyze app.products").update();

        var plan =
                ADMIN.sql("explain select * from app.product_list order by name, id limit 50")
                        .query(String.class)
                        .list();

        assertThat(plan)
                .anyMatch(step -> step.contains("ix_product_name"))
                .noneMatch(step -> step.contains("Sort"));
    }

    @Test
    void amountsAndCurrenciesAreReadAsTheyWereWritten() {
        addProduct("LMP-001", "Lampa", addCategory("Lampy"));

        var row =
                entities.createQuery(
                                "select r.price, r.priceCurrency, r.cost, r.costCurrency,"
                                        + " r.categoryName, r.categoryActive from ProductListRow r",
                                Object[].class)
                        .getSingleResult();

        assertThat(row)
                .containsExactly(
                        new BigDecimal("129.99"),
                        "PLN",
                        new BigDecimal("80.00"),
                        "PLN",
                        "Lampy",
                        true);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "price = -0.01",
                "cost = -0.01",
                "price_currency = 'USD'",
                "cost_currency = 'USD'",
                "vat_category = 'luxury'",
                "low_stock_threshold = -1",
            })
    void wrongDataIsStopped(String change) {
        addProduct("LMP-001", "Lampa", addCategory("Lampy"));

        assertThatThrownBy(() -> ADMIN.sql("update app.products set " + change).update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void historyKeepsTheOldAndTheNewValueOfWhatChanged() {
        var category = addCategory("Lampy");
        var product = addProduct("LMP-001", "Lampa", category);
        ADMIN.sql("update app.categories set name = 'Oświetlenie', version = 2").update();
        ADMIN.sql("update app.categories set active = false, version = 3").update();
        ADMIN.sql("update app.products set price = 139.99, version = 2").update();
        // The version alone is not a change of data.
        ADMIN.sql("update app.products set version = 3").update();

        assertThat(changesOf("categories", category))
                .containsExactly(
                        new Change(
                                "insert",
                                "{\"name\": {\"new\": \"Lampy\", \"old\": null},"
                                        + " \"active\": {\"new\": true, \"old\": null}}"),
                        new Change(
                                "update",
                                "{\"name\": {\"new\": \"Oświetlenie\", \"old\": \"Lampy\"}}"),
                        new Change("update", "{\"active\": {\"new\": false, \"old\": true}}"));

        var changes = changesOf("products", product);
        assertThat(changes).extracting(Change::operation).containsExactly("insert", "update");
        assertThat(changes.getLast().changes())
                .isEqualTo("{\"price\": {\"new\": 139.99, \"old\": 129.99}}");
        assertThat(keysOfTheFirstChange(product))
                .containsExactlyInAnyOrder(
                        "sku",
                        "name",
                        "description",
                        "category_id",
                        "price",
                        "price_currency",
                        "cost",
                        "cost_currency",
                        "vat_category",
                        "low_stock_threshold",
                        "active");
        assertThat(
                        ADMIN.sql("select distinct actor_id from audit.change_log")
                                .query(UUID.class)
                                .list())
                .containsExactly(EWA);
    }

    private static List<Change> changesOf(String table, UUID id) {
        return ADMIN.sql(
                        "select operation, changes::text from audit.change_log"
                                + " where table_name = ? and row_id = ? order by id")
                .params(table, id)
                .query(Change.class)
                .list();
    }

    private static List<String> keysOfTheFirstChange(UUID id) {
        return ADMIN.sql(
                        "select jsonb_object_keys(changes) from audit.change_log"
                                + " where row_id = ? and operation = 'insert'")
                .param(id)
                .query(String.class)
                .list();
    }
}
