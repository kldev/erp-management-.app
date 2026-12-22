package erp;

import static org.assertj.core.api.Assertions.assertThat;

import erp.catalog.CatalogRows;
import erp.purchasing.SupplierRows;
import erp.sales.CustomerRows;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

/** Goods on their whole way, from the supplier to the paid invoice, each step by its own person. */
class TradeIT extends TradeSupport {

    @Test
    void goodsAreBoughtSoldAndPaidFor() throws Exception {
        var buyer = person("jan", "purchasing");
        var warehouse = person("olga", "warehouse");
        var sales = person("piotr", "sales");
        var finance = person("ewa", "finance");
        var supplier = SupplierRows.addSupplier("Światło", "1234563218");
        var customer = CustomerRows.addCompany("Biuro Plus", "PL", "1234563218");
        var lamp =
                CatalogRows.addProduct(
                        "LMP-001", "Lampa biurkowa", CatalogRows.addCategory("Lampy"));

        var purchase =
                created(
                        buyer,
                        "/api/purchases",
                        """
                        {"supplierId":"%s","currency":"PLN","lines":[{"productId":"%s","quantity":100,
                        "unitCost":{"amount":"80.00","currency":"PLN"}}]}
                        """
                                .formatted(supplier, lamp));
        assertVersion(move(buyer, purchase, "submit", 1), 2);
        assertVersion(move(buyer, purchase, "approve", 2), 3);
        assertThat(amount(buyer, purchase, "/netTotal")).isEqualTo("8000.00");
        var order =
                """
                {"customerId":"%s","currency":"PLN","pickup":true,"lines":[
                {"productId":"%s","quantity":30,"discount":"10"}]}
                """
                        .formatted(customer, lamp);
        assertRefused(create(sales, "/api/orders", order), 409, "stock.not_enough");
        assertVersion(move(warehouse, purchase, "receive", 3), 4);
        assertThat(stock(warehouse, lamp)).isEqualTo(100);

        var sold = created(sales, "/api/orders", order);
        assertThat(amount(sales, sold, "/netTotal")).isEqualTo("3509.73");
        assertThat(stock(warehouse, lamp)).isEqualTo(70);

        var dueDate = LocalDate.now(ZoneId.of("Europe/Warsaw")).plusDays(14);
        var invoice =
                created(
                        finance,
                        "/api/invoices/from-order",
                        "{\"orderId\":\"%s\",\"dueDate\":\"%s\"}"
                                .formatted(sold.substring(sold.lastIndexOf('/') + 1), dueDate));
        assertThat(move(finance, invoice, "send", 1).statusCode()).isEqualTo(200);
        var version = json(call(sales, "GET", sold)).get("version").asLong();
        assertVersion(move(sales, sold, "ship", version), version + 1);
        assertVersion(move(sales, sold, "deliver", version + 1), version + 2);
        assertVersion(move(finance, invoice, "pay", 2), 3);

        assertThat(json(call(finance, "GET", invoice)).get("status").asString()).isEqualTo("paid");
        assertThat(amount(finance, invoice, "/totals/vat")).isEqualTo("807.24");
        assertThat(amount(finance, invoice, "/totals/gross")).isEqualTo("4316.97");
        assertThat(stock(warehouse, lamp)).isEqualTo(70);
        var movements = json(call(warehouse, "GET", "/api/stock/" + lamp + "/movements"));
        assertThat(movements.get("items").valueStream().map(item -> item.get("change").asInt()))
                .containsExactly(-30, 100);
    }
}
