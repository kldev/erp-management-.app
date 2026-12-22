package erp.reports;

import static erp.tax.RateRows.setRate;
import static org.assertj.core.api.Assertions.assertThat;

import erp.catalog.CatalogRows;
import erp.invoicing.InvoicesSupport;
import erp.sales.CustomerRows;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class SalesReportIT extends InvoicesSupport {

    private static final LocalDate DAY = LocalDate.of(2026, 10, 15);

    private int lastNumber;

    @Test
    void sumsInvoicesByMonthCustomerAndProduct() throws Exception {
        var plus = customer;
        // 2 x 129.99 of the lamp.
        sent(pathOf(invoiceOrder(json(create(order(line(lamp, 2, null)))))), DAY);
        sent(draft(service("Dojazd", "reduced", 1, "50.00")), DAY.plusMonths(2));
        var lingua = customer = CustomerRows.addPerson("Lingua");
        sent(
                pathOf(
                        invoiceOrder(
                                json(create(order(line(lamp, 1, null), line(chair, 3, "10")))))),
                DAY);

        var report = report(DAY, DAY.plusMonths(2));

        assertThat(report.get("from").asString()).isEqualTo("2026-10-15");
        assertThat(report.get("to").asString()).isEqualTo("2026-12-15");
        assertThat(report.get("invoices").asInt()).isEqualTo(3);
        assertThat(money(report, "net")).isEqualTo("790.94");
        // 23% of 259.98, 129.99 and 350.97, and 8% of 50.00.
        assertThat(money(report, "vat")).isEqualTo("174.42");
        assertThat(money(report, "gross")).isEqualTo("965.36");
        assertThat(report.at("/net/currency").asString()).isEqualTo("PLN");
        assertThat(report.get("months"))
                .extracting(month -> month.get("month").asString() + " " + money(month, "net"))
                .containsExactly("2026-10-01 740.94", "2026-11-01 0.00", "2026-12-01 50.00");
        assertThat(report.get("customers"))
                .extracting(row ->
                        row.get("id").asString()
                                + " "
                                + row.get("name").asString()
                                + " "
                                + money(row, "net"))
                .containsExactly(lingua + " Lingua 480.96", plus + " Biuro Plus 309.98");
        assertThat(report.get("products"))
                .extracting(SalesReportIT::product)
                .containsExactly("LMP-001 Lampa biurkowa 3 389.97", "KRZ-001 Krzesło 3 350.97");
        assertThat(money(report, "services")).isEqualTo("50.00");
        assertThat(money(report, "otherCustomers")).isEqualTo("0.00");
        assertThat(money(report, "otherProducts")).isEqualTo("0.00");
    }

    @Test
    void bothEndsOfThePeriodCount() throws Exception {
        for (var day : IntStream.rangeClosed(-1, 3).mapToObj(DAY::plusDays).toList()) {
            sent(draft(service("Dojazd", "standard", 1, "1.00")), day);
        }

        assertThat(money(report(DAY, DAY.plusDays(2)), "net")).isEqualTo("3.00");
        assertThat(money(report(DAY, DAY), "net")).isEqualTo("1.00");
    }

    @Test
    void onlySentAndPaidInvoicesAreSales() throws Exception {
        assertThat(create(order(line(lamp, 1, null))).statusCode()).isEqualTo(201);
        var path = draft(service("Dojazd", "standard", 1, "100.00"));
        assertThat(money(today(), "net")).isEqualTo("0.00");

        assertThat(moveInvoice(path, "send", 1).statusCode()).isEqualTo(200);
        assertThat(money(today(), "net")).isEqualTo("100.00");
        assertThat(moveInvoice(path, "pay", 2).statusCode()).isEqualTo(200);
        assertThat(money(today(), "net")).isEqualTo("100.00");

        var cancelled = draft(service("Dojazd", "standard", 1, "7.00"));
        sent(cancelled, DAY);
        assertThat(money(report(DAY, DAY), "net")).isEqualTo("7.00");
        assertThat(moveInvoice(cancelled, "cancel", 2).statusCode()).isEqualTo(200);
        assertThat(money(report(DAY, DAY), "net")).isEqualTo("0.00");
    }

    @Test
    void anInvoiceInEuroCountsAtItsOwnRate() throws Exception {
        setRate("4.3000");
        var line = service("Dojazd", "standard", 1, "209.10");
        line.putObject("unitPrice").put("amount", "209.10").put("currency", "EUR");
        var path = pathOf(createInvoice(invoice(line).put("currency", "EUR")));
        assertThat(moveInvoice(path, "send", 1).statusCode()).isEqualTo(200);

        setRate("5.0000");

        assertThat(money(today(), "net")).isEqualTo("899.13");
        assertThat(money(today(), "vat")).isEqualTo("206.79");
    }

    @Test
    void whatIsBelowTheTenLargestGoesToTheOthers() throws Exception {
        var category = CatalogRows.addCategory("Lampy");
        for (var i = 1; i <= 12; i++) {
            customer = CustomerRows.addPerson("Customer " + i);
            var product = CatalogRows.addProduct("P-%02d".formatted(i), "Product " + i, category);
            fill(product, 100);
            // i x 129.99
            sent(pathOf(invoiceOrder(json(create(order(line(product, i, null)))))), DAY);
        }
        sent(draft(service("Dojazd", "standard", 1, "5000.00")), DAY);

        var report = report(DAY, DAY);

        assertThat(money(report, "net")).isEqualTo("15139.22");
        assertThat(report.get("customers")).hasSize(10);
        assertThat(report.at("/customers/0/name").asString()).isEqualTo("Customer 12");
        assertThat(report.at("/customers/9/name").asString()).isEqualTo("Customer 3");
        assertThat(money(report, "otherCustomers")).isEqualTo("389.97");
        assertThat(report.get("products")).hasSize(10);
        assertThat(report.at("/products/9/sku").asString()).isEqualTo("P-03");
        assertThat(money(report, "otherProducts")).isEqualTo("389.97");
        assertThat(money(report, "services")).isEqualTo("5000.00");
    }

    @Test
    void withoutSalesThereAreOnlyZeros() throws Exception {
        var report = report(DAY, DAY.plusMonths(1));

        assertThat(report.get("invoices").asInt()).isZero();
        assertThat(money(report, "gross")).isEqualTo("0.00");
        assertThat(report.get("months")).hasSize(2);
        assertThat(report.get("customers")).isEmpty();
        assertThat(report.get("products")).isEmpty();
    }

    @Test
    void refusesAWrongPeriod() throws Exception {
        assertInvalid(
                call(finance, "GET", "/api/reports/sales?to=2026-10-15"), "from general.required");
        assertInvalid(
                call(finance, "GET", "/api/reports/sales?from=2026-10-15"), "to general.required");
        assertInvalid(period("yesterday", "2026-10-15"), "from general.invalid_format");
        assertInvalid(period("2026-10-15", "2026-10-14"), "to general.out_of_range");
        assertInvalid(period("2026-10-15", "2027-10-16"), "to general.out_of_range");
    }

    @Test
    void salesMayNotReadReports() throws Exception {
        var path = "/api/reports/sales?from=2026-10-15&to=2026-10-15";
        assertRefused(call(key, "GET", path), 403, "general.not_allowed");
        assertRefused(call(null, "GET", path), 401, "general.not_signed_in");
    }

    private void sent(String path, LocalDate day) {
        markSent(path, "INV-" + ++lastNumber, day, day);
    }

    private JsonNode today() throws Exception {
        return report(TODAY, TODAY);
    }

    private JsonNode report(LocalDate from, LocalDate to) throws Exception {
        var response = period(from.toString(), to.toString());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return json(response);
    }

    private HttpResponse<String> period(String from, String to) throws Exception {
        return call(finance, "GET", "/api/reports/sales?from=" + from + "&to=" + to);
    }

    private static String product(JsonNode row) {
        return "%s %s %d %s"
                .formatted(
                        row.get("sku").asString(),
                        row.get("name").asString(),
                        row.get("pieces").asLong(),
                        money(row, "net"));
    }

    private static String money(JsonNode node, String field) {
        return node.at("/" + field + "/amount").asString();
    }
}
