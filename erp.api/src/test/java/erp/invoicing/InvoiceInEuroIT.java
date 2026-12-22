package erp.invoicing;

import static erp.tax.RateRows.removeRate;
import static erp.tax.RateRows.setRate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class InvoiceInEuroIT extends InvoicesSupport {

    @Test
    void anInvoiceKeepsTheAmountsOfTheOrderAndShowsVatInPln() throws Exception {
        var published = setRate("4.3000");
        var path = pathOf(invoiceOrder(orderInEuro()));

        var draft = shown(path);
        assertThat(draft.at("/exchangeRate").isNull()).isTrue();
        assertThat(draft.at("/totals/vatInPln").isNull()).isTrue();
        assertThat(draft.at("/totals/vat").toString()).isEqualTo(euro("187.73"));

        assertThat(moveInvoice(path, "send", 1).statusCode()).isEqualTo(200);

        var sent = shown(path);
        assertThat(sent.at("/exchangeRate").toString())
                .isEqualTo(
                        "{\"rate\":\"4.3000\",\"table\":\"246/A/NBP/2026\",\"date\":\"%s\"}"
                                .formatted(published));
        assertThat(sent.at("/totals/net").toString()).isEqualTo(euro("816.21"));
        assertThat(sent.at("/totals/vat").toString()).isEqualTo(euro("187.73"));
        assertThat(sent.at("/totals/gross").toString()).isEqualTo(euro("1003.94"));
        for (var place :
                new String[] {
                    "/totals/vatInPln", "/totals/rates/0/vatInPln", "/lines/0/vatInPln"
                }) {
            assertThat(sent.at(place).toString()).isEqualTo(pln("807.24"));
        }
        assertThat(json(call(finance, "GET", "/api/invoices")).at("/items/0/grossTotal").toString())
                .isEqualTo(euro("1003.94"));
    }

    @Test
    void anotherRateThanOfTheOrderChangesOnlyVatInPln() throws Exception {
        setRate("4.3000");
        var path = pathOf(invoiceOrder(orderInEuro()));
        setRate("4.0000");
        var answer = moveInvoice(path, "send", 1);
        // The next day neither the invoice nor a repeated move sees another rate.
        removeRate();

        assertThat(moveInvoice(path, "send", 1).body()).isEqualTo(answer.body());
        var sent = shown(path);
        assertThat(sent.at("/totals/gross").toString()).isEqualTo(euro("1003.94"));
        assertThat(sent.at("/totals/vatInPln").toString()).isEqualTo(pln("750.92"));
        assertThat(sent.at("/exchangeRate/rate").asString()).isEqualTo("4.0000");
        assertThat(moveInvoice(path, "pay", 2).statusCode()).isEqualTo(200);
        assertThat(shown(path).at("/totals/vatInPln").toString()).isEqualTo(pln("750.92"));
    }

    @Test
    void withoutARateADraftIsMadeAndChangedButNotSent() throws Exception {
        removeRate();
        var path = pathOf(createInvoice(inEuro("100.00")));
        var changed = inEuro("200.00").put("version", 1);
        assertVersion(call(finance, "PUT", path, changed.toString()), 2);

        assertRefused(moveInvoice(path, "send", 2), 409, "tax.exchange_rate_missing");

        assertThat(shown(path).get("status").asString()).isEqualTo("draft");
        assertThat(shown(path).get("number").isNull()).isTrue();
        // In PLN everything works, and the refused one has used up no number.
        var inPln = draft(service("Montaż", "standard", 1, "100"));
        assertThat(json(moveInvoice(inPln, "send", 1)).get("number").asString()).endsWith("-00001");
        assertThat(shown(inPln).at("/exchangeRate").isNull()).isTrue();
        assertThat(shown(inPln).at("/totals/vatInPln").isNull()).isTrue();
    }

    /** Three times 0.01 EUR. VAT of the sum would be 0.13. */
    @Test
    void vatInPlnIsRoundedOnEachLine() throws Exception {
        setRate("4.3000");
        var line = service("A", "standard", 1, "0.05");
        var path = pathOf(createInvoice(toEuro(invoice(line, line.deepCopy(), line.deepCopy()))));

        moveInvoice(path, "send", 1);

        var sent = shown(path);
        assertThat(sent.at("/lines/0/vatInPln").toString()).isEqualTo(pln("0.04"));
        assertThat(sent.at("/totals/vat").toString()).isEqualTo(euro("0.03"));
        assertThat(sent.at("/totals/vatInPln").toString()).isEqualTo(pln("0.12"));
        assertThat(sent.at("/totals/rates/0/vatInPln").toString()).isEqualTo(pln("0.12"));
    }

    @Test
    void theCurrencyOfADraftMayChange() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "100"));

        assertVersion(call(finance, "PUT", path, inEuro("30.00").put("version", 1).toString()), 2);

        assertThat(shown(path).at("/totals/gross").toString()).isEqualTo(euro("36.90"));
    }

    @Test
    void onePriceInAnotherCurrencyIsRefused() throws Exception {
        var mixed = inEuro("100.00");
        ((ObjectNode) mixed.at("/lines/0/unitPrice")).put("currency", "PLN");

        for (var response : List.of(createInvoice(mixed), preview(mixed))) {
            assertInvalid(response, "lines[0].unitPrice general.currency_not_supported");
        }
        assertInvalid(
                createInvoice(invoice(service("A", "standard", 1, "1")).put("currency", "USD")),
                "currency general.currency_not_supported");
    }

    @Test
    void aPreviewNeedsNoRate() throws Exception {
        removeRate();

        var preview = json(preview(inEuro("100.00")));

        assertThat(preview.at("/totals/gross").toString()).isEqualTo(euro("123.00"));
        assertThat(preview.at("/totals/vatInPln").isNull()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"exchange_rate", "exchange_rate_table", "exchange_rate_date"})
    void theRateOfASentInvoiceIsWholeAndNeverChanges(String column) throws Exception {
        setRate("4.3000");
        var path = pathOf(createInvoice(inEuro("100.00")));
        assertThatThrownBy(() ->
                        ADMIN.sql("update app.invoices set exchange_rate = 4.3 where id = ?::uuid")
                                .param(idOf(path))
                                .update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_invoice_exchange_rate");
        moveInvoice(path, "send", 1);

        assertThatThrownBy(
                        () -> ADMIN.sql("update app.invoices set " + column + " = null").update())
                .hasMessageContaining("Only a draft of an invoice can change");
    }

    @Test
    void historyHasTheRate() throws Exception {
        setRate("4.3000");
        var path = pathOf(createInvoice(inEuro("100.00")));
        moveInvoice(path, "send", 1);

        assertThat(
                        rows(
                                "select changes #>> '{exchange_rate,new}' from audit.change_log"
                                        + " where table_name = 'invoices' and operation = 'update'"))
                .containsExactly("4.3000");
    }

    private JsonNode orderInEuro() throws Exception {
        return json(create(order(line(lamp, 30, "10")).put("currency", "EUR")));
    }

    private ObjectNode inEuro(String price) {
        return toEuro(invoice(service("Montaż", "standard", 1, price)));
    }

    private static ObjectNode toEuro(ObjectNode invoice) {
        for (var line : invoice.get("lines")) {
            ((ObjectNode) line.get("unitPrice")).put("currency", "EUR");
        }
        return invoice.put("currency", "EUR");
    }

    private HttpResponse<String> preview(ObjectNode invoice) throws Exception {
        var body = JSON.createObjectNode();
        body.set("currency", invoice.get("currency"));
        body.set("lines", invoice.get("lines"));
        return call(finance, "POST", "/api/invoices/preview", body.toString());
    }

    private static String euro(String amount) {
        return "{\"amount\":\"" + amount + "\",\"currency\":\"EUR\"}";
    }

    private static String pln(String amount) {
        return "{\"amount\":\"" + amount + "\",\"currency\":\"PLN\"}";
    }
}
