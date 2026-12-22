package erp;

import static org.assertj.core.api.Assertions.assertThat;

import erp.catalog.CatalogRows;
import erp.sales.CustomerRows;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

/** Goods for a company in another EU country, on a day when VIES does not answer. */
class TradeToEuIT extends TradeSupport {

    @Test
    void goodsLeavePolandWithoutVatAndWithEvidence() throws Exception {
        var sales = person("piotr", "sales");
        var finance = person("ewa", "finance");
        var customer = CustomerRows.addCompany("Bürobedarf Nord", "DE", "136695976");
        var lamp =
                CatalogRows.addProduct(
                        "LMP-001", "Lampa biurkowa", CatalogRows.addCategory("Lampy"));
        var warehouse = person("olga", "warehouse");
        var count =
                create(
                        warehouse,
                        "/api/stock/" + lamp + "/adjustments",
                        "{\"change\":100,\"reason\":\"Count\"}");
        assertThat(count.statusCode()).as(count.body()).isLessThan(300);

        // The order and the goods do not wait for the check of the VAT number.
        var sold =
                created(
                        sales,
                        "/api/orders",
                        """
                        {"customerId":"%s","currency":"PLN","pickup":false,"deliveryAddress":{
                        "street":"Hafenstraße 12","postalCode":"10115","city":"Berlin","country":"DE"},
                        "lines":[{"productId":"%s","quantity":10}]}
                        """
                                .formatted(customer, lamp));
        assertThat(stock(warehouse, lamp)).isEqualTo(90);
        assertVersion(move(sales, sold, "ship", 1), 2);

        var today = LocalDate.now(ZoneId.of("Europe/Warsaw"));
        var invoice =
                created(
                        finance,
                        "/api/invoices/from-order",
                        "{\"orderId\":\"%s\",\"dueDate\":\"%s\"}"
                                .formatted(
                                        sold.substring(sold.lastIndexOf('/') + 1),
                                        today.plusDays(14)));
        assertThat(amount(finance, invoice, "/totals/gross")).isEqualTo("1598.88");
        assertRefused(move(finance, invoice, "send", 1), 409, "invoice.vat_number_not_checked");

        var confirm = "/api/customers/" + customer + "/confirm-vat-number";
        var confirmation = "{\"note\":\"Certificate of the tax office\",\"version\":1}";
        assertThat(call(finance, "POST", confirm, confirmation).statusCode()).isEqualTo(403);
        assertThat(call(sales, "POST", confirm, confirmation).statusCode()).isEqualTo(200);

        assertThat(amount(finance, invoice, "/expectedTotals/gross")).isEqualTo("1299.90");
        assertThat(move(finance, invoice, "send", 1).statusCode()).isEqualTo(200);
        assertThat(amount(finance, invoice, "/totals/vat")).isEqualTo("0.00");
        assertThat(amount(finance, invoice, "/totals/gross")).isEqualTo("1299.90");
        assertThat(withoutEvidence(finance)).isEqualTo(1);

        assertVersion(
                call(
                        finance,
                        "POST",
                        invoice + "/evidence",
                        "{\"kind\":\"cmr\",\"documentNumber\":\"CMR 7\",\"documentDate\":\"%s\",\"version\":2}"
                                .formatted(today)),
                3);
        assertThat(withoutEvidence(finance)).isZero();
        assertVersion(move(finance, invoice, "pay", 3), 4);

        var paid = json(call(finance, "GET", invoice));
        assertThat(paid.get("status").asString()).isEqualTo("paid");
        assertThat(paid.at("/totals/rates/0/taxBasis").asString()).isEqualTo("intra_eu_supply");
        assertThat(paid.at("/vatNumberCheck/confirmedBy").asString()).isEqualTo("piotr");
        assertThat(paid.at("/evidence/0/documentNumber").asString()).isEqualTo("CMR 7");
    }

    private int withoutEvidence(String key) throws Exception {
        return json(call(key, "GET", "/api/invoices?evidenceMissing=true")).get("items").size();
    }
}
