package erp;

import static erp.tax.RateRows.setRate;
import static org.assertj.core.api.Assertions.assertThat;

import erp.catalog.CatalogRows;
import erp.purchasing.SupplierRows;
import erp.sales.CustomerRows;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

/** The same way as in PLN, when both the supplier and the customer trade in EUR. */
class TradeInEuroIT extends TradeSupport {

    @Test
    void goodsAreBoughtSoldAndPaidForInEuro() throws Exception {
        setRate("4.3000");
        var author = person("jan", "purchasing");
        var colleague = person("adam", "purchasing");
        var warehouse = person("olga", "warehouse");
        var sales = person("piotr", "sales");
        var finance = person("ewa", "finance");
        var supplier = SupplierRows.addSupplier("Nordlicht Leuchten", "1234563218");
        var customer = CustomerRows.addCompany("Bürobedarf Nord", "DE", "136695976");
        var lamp =
                CatalogRows.addProduct(
                        "LMP-001", "Lampa biurkowa", CatalogRows.addCategory("Lampy"));

        var purchase =
                created(
                        author,
                        "/api/purchases",
                        """
                        {"supplierId":"%s","currency":"EUR","lines":[{"productId":"%s","quantity":100,
                        "unitCost":{"amount":"30.00","currency":"EUR"}}]}
                        """
                                .formatted(supplier, lamp));
        assertVersion(move(author, purchase, "submit", 1), 2);
        assertThat(amount(author, purchase, "/netTotal")).isEqualTo("3000.00");
        assertThat(amount(author, purchase, "/netTotalInPln")).isEqualTo("12900.00");
        assertRefused(
                move(author, purchase, "approve", 2), 403, "purchase_order.author_cannot_approve");
        assertVersion(move(colleague, purchase, "approve", 2), 3);
        assertVersion(move(warehouse, purchase, "receive", 3), 4);
        assertThat(stock(warehouse, lamp)).isEqualTo(100);

        var sold =
                created(
                        sales,
                        "/api/orders",
                        """
                        {"customerId":"%s","currency":"EUR","pickup":true,"lines":[
                        {"productId":"%s","quantity":30,"discount":"10"}]}
                        """
                                .formatted(customer, lamp));
        assertThat(amount(sales, sold, "/lines/0/unitPrice")).isEqualTo("30.23");
        assertThat(amount(sales, sold, "/netTotal")).isEqualTo("816.21");
        assertThat(stock(warehouse, lamp)).isEqualTo(70);

        var dueDate = LocalDate.now(ZoneId.of("Europe/Warsaw")).plusDays(14);
        var invoice =
                created(
                        finance,
                        "/api/invoices/from-order",
                        "{\"orderId\":\"%s\",\"dueDate\":\"%s\"}"
                                .formatted(sold.substring(sold.lastIndexOf('/') + 1), dueDate));
        assertThat(move(finance, invoice, "send", 1).statusCode()).isEqualTo(200);
        assertVersion(move(finance, invoice, "pay", 2), 3);

        var paid = json(call(finance, "GET", invoice));
        assertThat(paid.get("status").asString()).isEqualTo("paid");
        assertThat(paid.at("/exchangeRate/rate").asString()).isEqualTo("4.3000");
        assertThat(paid.at("/totals/vat/amount").asString()).isEqualTo("187.73");
        assertThat(paid.at("/totals/gross/amount").asString()).isEqualTo("1003.94");
        assertThat(paid.at("/totals/gross/currency").asString()).isEqualTo("EUR");
        assertThat(paid.at("/totals/vatInPln/amount").asString()).isEqualTo("807.24");
        assertThat(paid.at("/totals/vatInPln/currency").asString()).isEqualTo("PLN");
    }
}
