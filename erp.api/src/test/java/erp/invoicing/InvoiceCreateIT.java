package erp.invoicing;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.node.ObjectNode;

class InvoiceCreateIT extends InvoicesSupport {

    private static final String INVOICES =
            "select concat_ws('|', status, number, order_id, customer_id, delivery_country, currency,"
                    + " due_date, net_total, vat_total, gross_total, version, created_by)"
                    + " from app.invoices";
    private static final String LINES =
            "select concat_ws('|', coalesce(sku, '-'), name, vat_category, quantity, unit_price,"
                    + " discount, net, vat_rate, vat_country, tax_basis, vat, gross)"
                    + " from app.invoice_lines order by position";

    @Test
    void anInvoiceTakesTheLinesOfItsOrder() throws Exception {
        var order = json(create(order(line(lamp, 30, "10"), line(chair, 1, null))));
        // The order keeps its own prices, and its customer may be inactive by now.
        ADMIN.sql("update app.products set price = 1, vat_category = 'zero'").update();
        ADMIN.sql("update app.customers set active = false").update();

        var response = invoiceOrder(order);

        assertThat(response.statusCode()).isEqualTo(201);
        var created = json(response);
        assertThat(created.get("version").asLong()).isEqualTo(1);
        assertThat(response.headers().firstValue("Location"))
                .contains("/api/invoices/" + created.get("id").asString());
        assertThat(rows(INVOICES))
                .containsExactly(
                        "draft|%s|%s|PL|PLN|%s|3639.72|837.14|4476.86|1|%s"
                                .formatted(
                                        order.get("id").asString(),
                                        customer,
                                        TODAY.plusDays(14),
                                        ewa));
        assertThat(rows(LINES))
                .containsExactly(
                        "LMP-001|Lampa biurkowa|standard|30|129.99|10.00|3509.73|23.00|PL|domestic|807.24|4316.97",
                        "KRZ-001|Krzesło|standard|1|129.99|0.00|129.99|23.00|PL|domestic|29.90|159.89");
        assertThat(rows("select version from app.orders")).containsExactly("2");
        assertThat(rows("select kind from app.document_numbers")).containsExactly("SO");
    }

    @Test
    void anOrderIsInvoicedOnce() throws Exception {
        var order = json(create(order(line(lamp, 1, null))));
        assertThat(invoiceOrder(order).statusCode()).isEqualTo(201);

        assertRefused(invoiceOrder(order), 409, "invoice.order_already_invoiced");

        ADMIN.sql("update app.invoices set status = 'cancelled', cancelled_at = now()").update();
        assertThat(invoiceOrder(order).statusCode()).isEqualTo(201);
    }

    @Test
    void aCancelledOrderIsNotInvoiced() throws Exception {
        var order = json(create(order(line(lamp, 1, null))));
        assertVersion(move(order, "cancel", 1), 2);

        assertRefused(invoiceOrder(order), 409, "invoice.order_cancelled");
        assertThat(rows(INVOICES)).isEmpty();
    }

    @Test
    void wrongDataOfAnOrderInvoiceIsRefused() throws Exception {
        assertInvalid(
                call(finance, "POST", "/api/invoices/from-order", "{}"),
                "orderId general.required",
                "dueDate general.required");
        assertInvalid(
                invoiceOrder(UUID.randomUUID().toString(), "0026-10-23"),
                "dueDate general.out_of_range",
                "orderId general.unknown_reference");
        assertInvalid(
                invoiceOrder(UUID.randomUUID().toString(), "2026-02-30"),
                "dueDate general.invalid_format");
    }

    @Test
    void anInvoiceWithoutAnOrderHasItsOwnLines() throws Exception {
        var response =
                createInvoice(
                        invoice(
                                service(" Montaż mebli ", "standard", 3, "1.11"),
                                service("Montaż mebli", "reduced", 1, "20")));

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(rows(INVOICES))
                .containsExactly(
                        "draft|%s|PL|PLN|%s|23.33|2.37|25.70|1|%s"
                                .formatted(customer, TODAY.plusDays(14), ewa));
        assertThat(rows(LINES))
                .containsExactly(
                        "-|Montaż mebli|standard|3|1.11|0.00|3.33|23.00|PL|domestic|0.77|4.10",
                        "-|Montaż mebli|reduced|1|20.00|0.00|20.00|8.00|PL|domestic|1.60|21.60");
        assertThat(stockOfProduct(lamp)).isEqualTo(100);
    }

    @Test
    void anInactiveCustomerIsRefused() throws Exception {
        ADMIN.sql("update app.customers set active = false").update();

        assertRefused(
                createInvoice(invoice(service("Montaż", "standard", 1, "10"))),
                409,
                "invoice.customer_inactive");
        assertThat(rows(INVOICES)).isEmpty();
    }

    @Test
    void reportsAllErrorsAtOnce() throws Exception {
        assertInvalid(
                call(finance, "POST", "/api/invoices", "{}"),
                "customerId general.required",
                "currency general.required",
                "dueDate general.required",
                "lines invoice.no_lines");
        var wrong =
                invoice(
                                service("x".repeat(201), "luxury", 0, "1.001"),
                                service(null, null, null, null))
                        .put("customerId", UUID.randomUUID().toString())
                        .put("dueDate", "2100-01-01");
        assertInvalid(
                createInvoice(wrong),
                "dueDate general.out_of_range",
                "lines[0].name general.too_long",
                "lines[0].vatCategory tax.unknown_category",
                "lines[0].quantity general.out_of_range",
                "lines[0].unitPrice general.out_of_range",
                "lines[1].name general.required",
                "lines[1].vatCategory general.required",
                "lines[1].quantity general.required",
                "lines[1].unitPrice general.required",
                "customerId general.unknown_reference");
        assertInvalid(
                call(
                        finance,
                        "POST",
                        "/api/invoices",
                        invoice(service("Montaż", "standard", 7, "1"))
                                .toString()
                                .replace("\"quantity\":7", "\"quantity\":1.5")),
                "lines[0].quantity general.invalid_format");
        assertThat(rows(INVOICES)).isEmpty();
    }

    @Test
    void aPreviewCountsAndSavesNothing() throws Exception {
        var response =
                preview(
                        lines(
                                service("A", "zero", 1, "10"),
                                service("B", "standard", 1, "1.11"),
                                service("C", "standard", 1, "1.11"),
                                service("D", "standard", 1, "1.11")));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body())
                .isEqualTo(
                        """
                        {"lines":[%s,%s,%s,%s],"totals":{%s,"rates":[\
                        {"vatRate":"23.00","vatCountry":"PL","taxBasis":"domestic",%s},\
                        {"vatRate":"0.00","vatCountry":"PL","taxBasis":"domestic",%s}]}}\
                        """
                                .formatted(
                                        previewed("10.00", "0.00", "0.00", "10.00"),
                                        previewed("1.11", "23.00", "0.26", "1.37"),
                                        previewed("1.11", "23.00", "0.26", "1.37"),
                                        previewed("1.11", "23.00", "0.26", "1.37"),
                                        sums("13.33", "0.78", "14.11"),
                                        sums("3.33", "0.78", "4.11"),
                                        sums("10.00", "0.00", "10.00")));
        assertThat(rows(INVOICES)).isEmpty();
    }

    @Test
    void aPreviewReportsWrongLines() throws Exception {
        assertInvalid(
                preview(JSON.createObjectNode()),
                "currency general.required",
                "lines invoice.no_lines");
        assertInvalid(
                preview(lines(service("", "standard", 1, "-1"))),
                "lines[0].name general.required",
                "lines[0].unitPrice general.out_of_range");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/invoices", "/api/invoices/from-order", "/api/invoices/preview"})
    void onlyFinanceMayInvoice(String path) throws Exception {
        assertRefused(call(null, "POST", path, "{}"), 401, "general.not_signed_in");
        addAccount("olga@example.com", "warehouse");
        for (var session : List.of(key, signIn("olga@example.com"))) {
            assertRefused(call(session, "POST", path, "{}"), 403, "general.not_allowed");
        }
    }

    private HttpResponse<String> preview(ObjectNode lines) throws Exception {
        return call(finance, "POST", "/api/invoices/preview", lines.toString());
    }

    private static String previewed(String net, String rate, String vat, String gross) {
        return "{\"net\":%s,\"vatRate\":\"%s\",\"vat\":%s,\"gross\":%s}"
                .formatted(pln(net), rate, pln(vat), pln(gross));
    }

    private static String sums(String net, String vat, String gross) {
        return "\"net\":%s,\"vat\":%s,\"gross\":%s,\"vatInPln\":null"
                .formatted(pln(net), pln(vat), pln(gross));
    }

    private static String pln(String amount) {
        return "{\"amount\":\"%s\",\"currency\":\"PLN\"}".formatted(amount);
    }
}
