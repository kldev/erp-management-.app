package erp.reports;

import static erp.tax.RateRows.setRate;
import static org.assertj.core.api.Assertions.assertThat;

import erp.invoicing.InvoicesSupport;
import erp.sales.CustomerRows;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class ReceivablesIT extends InvoicesSupport {

    private static final String PATH = "/api/reports/receivables";
    private static final String NOTHING = "0.00 0.00 0.00 0.00 0.00 0.00";

    @Test
    void showsWhoHasToPayAndHowLate() throws Exception {
        // 100.00 net is 123.00 gross.
        var hotel = customer = CustomerRows.addPerson("Hotel");
        overdue(31, "100.00", "INV-1");
        var lingua = customer = CustomerRows.addPerson("Lingua");
        overdue(0, "1000.00", "INV-2");
        overdue(1, "10.00", "INV-3");
        overdue(91, "20.00", "INV-4");

        var report = report();

        assertThat(report.get("day").asString()).isEqualTo(TODAY.toString());
        assertThat(amounts(report)).isEqualTo("1389.90 1230.00 12.30 123.00 0.00 24.60");
        assertThat(report.get("customers"))
                .extracting(ReceivablesIT::line)
                .containsExactly(
                        hotel + " Hotel 123.00 0.00 0.00 123.00 0.00 0.00",
                        lingua + " Lingua 1266.90 1230.00 12.30 0.00 0.00 24.60");
    }

    @Test
    void onlyASentInvoiceWaitsForThePayment() throws Exception {
        var path = draft(service("Dojazd", "standard", 1, "100.00"));
        assertThat(amounts(report())).isEqualTo(NOTHING);

        assertThat(moveInvoice(path, "send", 1).statusCode()).isEqualTo(200);
        assertThat(amounts(report())).startsWith("123.00 123.00");

        assertThat(moveInvoice(path, "pay", 2).statusCode()).isEqualTo(200);
        assertThat(amounts(report())).isEqualTo(NOTHING);

        var cancelled = overdue(5, "100.00", "INV-X");
        assertThat(amounts(report())).startsWith("123.00 0.00 123.00");
        assertThat(moveInvoice(cancelled, "cancel", 2).statusCode()).isEqualTo(200);
        assertThat(amounts(report())).isEqualTo(NOTHING);
        assertThat(report().get("customers")).isEmpty();
    }

    @Test
    void anInvoiceInEuroCountsAtItsOwnRate() throws Exception {
        setRate("4.3000");
        var line = service("Dojazd", "standard", 1, "209.10");
        line.putObject("unitPrice").put("amount", "209.10").put("currency", "EUR");
        var path = pathOf(createInvoice(invoice(line).put("currency", "EUR")));
        assertThat(moveInvoice(path, "send", 1).statusCode()).isEqualTo(200);
        // 899.13 net and 206.79 VAT, each rounded on the line.
        assertThat(amounts(report())).startsWith("1105.92 1105.92");

        setRate("5.0000");

        assertThat(amounts(report())).startsWith("1105.92 1105.92");
    }

    @Test
    void theNameIsTheCurrentOne() throws Exception {
        customer = CustomerRows.addPerson("Old name");
        overdue(1, "100.00", "INV-1");
        ADMIN.sql("update app.customers set name = 'New name' where id = ?")
                .param(customer)
                .update();

        assertThat(report().at("/customers/0/name").asString()).isEqualTo("New name");
    }

    @Test
    void salesMayNotReadReports() throws Exception {
        assertRefused(call(key, "GET", PATH), 403, "general.not_allowed");
        assertRefused(call(null, "GET", PATH), 401, "general.not_signed_in");
    }

    private String overdue(int days, String net, String number) throws Exception {
        var path = draft(service("Dojazd", "standard", 1, net));
        markSent(path, number, TODAY.minusDays(days + 14), TODAY.minusDays(days));
        return path;
    }

    private JsonNode report() throws Exception {
        var response = call(finance, "GET", PATH);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return json(response);
    }

    private static String line(JsonNode customer) {
        return UUID.fromString(customer.get("id").asString())
                + " "
                + customer.get("name").asString()
                + " "
                + amounts(customer);
    }

    /** All together, before the due date, then the later and later ones. */
    private static String amounts(JsonNode node) {
        var amounts = node.get("amounts");
        return String.join(
                " ",
                amounts.at("/total/amount").asString(),
                amounts.at("/notOverdue/amount").asString(),
                amounts.at("/upTo30Days/amount").asString(),
                amounts.at("/upTo60Days/amount").asString(),
                amounts.at("/upTo90Days/amount").asString(),
                amounts.at("/longer/amount").asString());
    }
}
