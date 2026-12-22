package erp.reports;

import static org.assertj.core.api.Assertions.assertThat;

import erp.catalog.CatalogRows;
import erp.testing.ApiSupport;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class StockValueIT extends ApiSupport {

    private String key;

    @BeforeEach
    void finance() throws Exception {
        addAccount("ewa@example.com", "finance");
        key = signIn("ewa@example.com");
    }

    @Test
    void sumsPiecesAtTheCurrentCostInEachCategory() throws Exception {
        var lamps = CatalogRows.addCategory("Lampy");
        var chairs = CatalogRows.addCategory("Krzesła");
        inStock("LMP-001", lamps, "80.00", 3);
        inStock("LMP-002", lamps, "0.35", 7);
        inStock("KRZ-003", chairs, "48.50", 70);

        var report = report();

        assertThat(report.get("categories"))
                .extracting(StockValueIT::line)
                .containsExactly("Krzesła|1|70|3395.00 PLN", "Lampy|2|10|242.45 PLN");
        assertThat(report.get("products").asLong()).isEqualTo(3);
        assertThat(report.get("pieces").asLong()).isEqualTo(80);
        assertThat(money(report)).isEqualTo("3637.45 PLN");
    }

    @Test
    void theCostIsTheOneFromTheCatalogNow() throws Exception {
        var chair = inStock("KRZ-003", CatalogRows.addCategory("Krzesła"), "48.50", 10);
        assertThat(money(report())).isEqualTo("485.00 PLN");

        ADMIN.sql("update app.products set cost = 50 where id = ?").param(chair).update();

        assertThat(money(report())).isEqualTo("500.00 PLN");
    }

    @Test
    void goodsThatLieThereCountAlsoWhenInactive() throws Exception {
        var rugs = CatalogRows.addCategory("Dywany");
        inStock("DYW-001", rugs, "100.00", 2);
        inStock("DYW-002", rugs, "100.00", 0);
        CatalogRows.addProduct("DYW-003", "Dywan", rugs);
        CatalogRows.addCategory("Lampy");
        ADMIN.sql("update app.products set active = false").update();
        ADMIN.sql("update app.categories set active = false").update();

        var report = report();

        assertThat(report.get("categories"))
                .extracting(StockValueIT::line)
                .containsExactly("Dywany|1|2|200.00 PLN");
    }

    @Test
    void anEmptyWarehouseIsWorthZero() throws Exception {
        var report = report();

        assertThat(report.get("categories")).isEmpty();
        assertThat(report.get("pieces").asLong()).isZero();
        assertThat(money(report)).isEqualTo("0.00 PLN");
    }

    @ParameterizedTest
    @ValueSource(strings = {"sales", "warehouse", "purchasing", "hr"})
    void onlyFinanceAndAdministratorsReadReports(String role) throws Exception {
        addAccount("adam@example.com", "administrator");
        assertThat(call(signIn("adam@example.com"), "GET", PATH).statusCode()).isEqualTo(200);

        addAccount("piotr@example.com", role);
        assertRefused(call(signIn("piotr@example.com"), "GET", PATH), 403, "general.not_allowed");
        assertRefused(call(null, "GET", PATH), 401, "general.not_signed_in");
    }

    private static final String PATH = "/api/reports/stock-value";

    private JsonNode report() throws Exception {
        var response = call(key, "GET", PATH);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return json(response);
    }

    private static UUID inStock(String sku, UUID category, String cost, int pieces) {
        var product = CatalogRows.addProduct(sku, sku, category);
        ADMIN.sql("update app.products set cost = ? where id = ?")
                .params(new BigDecimal(cost), product)
                .update();
        ADMIN.sql("insert into app.stock_items values (?, ?)").params(product, pieces).update();
        return product;
    }

    private static String line(JsonNode category) {
        return "%s|%d|%d|%s"
                .formatted(
                        category.get("name").asString(),
                        category.get("products").asLong(),
                        category.get("pieces").asLong(),
                        money(category));
    }

    private static String money(JsonNode node) {
        return node.at("/value/amount").asString() + " " + node.at("/value/currency").asString();
    }
}
