package erp.invoicing;

import static org.assertj.core.api.Assertions.assertThat;

import erp.sales.CustomerRows;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class InvoiceStatusIT extends InvoicesSupport {

    /** The rates come from a migration, so they are not cleaned before each test. */
    @AfterEach
    void removeNewRates() {
        ADMIN.sql("delete from app.vat_rates where valid_from > '2011-01-01'").update();
    }

    @Test
    void sendingGivesANumberAndFixesTheData() throws Exception {
        var path = pathOf(invoiceOrder(json(create(order(line(lamp, 30, "10"))))));
        // The invoice takes the customer as they are now, also when nobody may order any more.
        ADMIN.sql("update app.customers set name = 'Biuro Minus', active = false").update();

        var response = moveInvoice(path, "send", 1);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo(sent(2, 1, "4316.97"));
        ADMIN.sql(
                        "update app.customers set kind = 'person', name = 'X', street = 'X',"
                                + " tax_country = null, tax_number = null")
                .update();
        addStandardRate(1);

        var shown = shown(path);
        assertThat(shown.get("status").asString()).isEqualTo("sent");
        assertThat(shown.get("number").asString()).isEqualTo(number(1));
        assertThat(shown.get("issueDate").asString()).isEqualTo(TODAY.toString());
        assertThat(shown.at("/buyer").toString())
                .isEqualTo(
                        """
                        {"kind":"company","name":"Biuro Minus",\
                        "taxNumber":{"country":"PL","number":"1234563218"},\
                        "address":{"street":"Długa 1","postalCode":"30-001","city":"Kraków",\
                        "country":"PL"}}\
                        """);
        assertThat(shown.at("/totals/vat/amount").asString()).isEqualTo("807.24");
        assertThat(shown.at("/lines/0/vatRate").asString()).isEqualTo("23.00");
    }

    @Test
    void aPersonHasNoTaxNumberOnTheInvoice() throws Exception {
        var jan = CustomerRows.addPerson("Jan Nowak");
        var path =
                pathOf(
                        createInvoice(
                                invoice(service("Montaż", "standard", 1, "10"))
                                        .put("customerId", jan.toString())));

        assertThat(moveInvoice(path, "send", 1).body()).isEqualTo(sent(2, 1, "12.30"));

        assertThat(shown(path).at("/buyer/kind").asString()).isEqualTo("person");
        assertThat(shown(path).at("/buyer/taxNumber").isNull()).isTrue();
    }

    @Test
    void sendingCountsTheVatOfItsDay() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "100"));
        addStandardRate(1);
        assertThat(shown(path).at("/totals/gross/amount").asString()).isEqualTo("123.00");
        ADMIN.sql("update app.vat_rates set valid_from = ? where rate = 24.5")
                .param(TODAY)
                .update();

        assertThat(moveInvoice(path, "send", 1).body()).isEqualTo(sent(2, 1, "124.50"));

        var shown = shown(path);
        assertThat(shown.at("/lines/0/vatRate").asString()).isEqualTo("24.50");
        assertThat(shown.at("/totals/vat/amount").asString()).isEqualTo("24.50");
    }

    @Test
    void anInvoiceIsSentUntilItsDueDateAndNotLater() throws Exception {
        var onTime = draftDue(0);
        var late = draftDue(-1);

        assertRefused(moveInvoice(late, "send", 1), 409, "invoice.due_date_passed");
        assertThat(moveInvoice(onTime, "send", 1).body()).isEqualTo(sent(2, 1, "12.30"));
    }

    @Test
    void repeatedMovesChangeNothing() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        moveInvoice(path, "send", 1);
        // Also with an old version, and without the new data of the customer.
        ADMIN.sql("update app.customers set name = 'X'").update();
        assertThat(moveInvoice(path, "send", 1).body()).isEqualTo(sent(2, 1, "12.30"));
        assertThat(shown(path).at("/buyer/name").asString()).isEqualTo("Biuro Plus");

        assertVersion(moveInvoice(path, "pay", 2), 3);
        assertVersion(moveInvoice(path, "pay", 2), 3);

        var other = draft(service("Montaż", "standard", 1, "10"));
        moveInvoice(other, "send", 1);
        assertVersion(moveInvoice(other, "cancel", 2), 3);
        assertVersion(moveInvoice(other, "cancel", 1), 3);

        assertThat(rows("select last_number from app.document_numbers where kind = 'INV'"))
                .containsExactly("2");
        assertThat(rows("select operation from audit.change_log where table_name = 'invoices'"))
                .containsExactly("insert", "update", "update", "insert", "update", "update");
        assertThat(shown(path).get("paidAt").isNull()).isFalse();
        assertThat(shown(other).get("cancelledAt").isNull()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
        "draft, pay, invoice.not_sent",
        "paid, send, invoice.not_draft",
        "paid, cancel, invoice.already_paid",
        "cancelled, send, invoice.not_draft",
        "cancelled, pay, invoice.not_sent",
    })
    void aMoveThatIsNotAllowedIsRefused(String status, String move, String code) throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        var version = 1L;
        if (!status.equals("draft")) {
            moveInvoice(path, "send", 1);
            moveInvoice(path, status.equals("paid") ? "pay" : "cancel", 2);
            version = 3;
        }

        assertRefused(moveInvoice(path, move, version), 409, code);
        assertThat(shown(path).get("status").asString()).isEqualTo(status);
    }

    @Test
    void anOrderGetsANewInvoiceWithTheNextNumberAfterCancelling() throws Exception {
        var order = json(create(order(line(lamp, 1, null))));
        var first = pathOf(invoiceOrder(order));
        moveInvoice(first, "send", 1);
        moveInvoice(first, "cancel", 2);

        var second = pathOf(invoiceOrder(order));
        assertThat(json(moveInvoice(second, "send", 1)).get("number").asString())
                .isEqualTo(number(2));

        assertThat(shown(first).get("number").asString()).isEqualTo(number(1));
        assertThat(shown(first).get("status").asString()).isEqualTo("cancelled");
    }

    @Test
    void aCancelledDraftHasNoNumber() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));

        assertVersion(moveInvoice(path, "cancel", 1), 2);

        assertThat(shown(path).get("number").isNull()).isTrue();
        assertThat(shown(path).get("status").asString()).isEqualTo("cancelled");
        assertRefused(call(finance, "DELETE", path + "?version=2"), 409, "invoice.not_draft");
    }

    @Test
    void aMoveNeedsTheCurrentVersion() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        assertRefused(moveInvoice(path, "send", 7), 409, "general.stale_version");
        assertRefused(moveInvoice(path, "cancel", 7), 409, "general.stale_version");
        moveInvoice(path, "send", 1);
        assertRefused(moveInvoice(path, "pay", 1), 409, "general.stale_version");

        assertThat(shown(path).get("number").asString()).isEqualTo(number(1));
        assertThat(shown(path).get("status").asString()).isEqualTo("sent");
    }

    @ParameterizedTest
    @ValueSource(strings = {"send", "pay", "cancel"})
    void everyMoveIsGuarded(String move) throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        assertInvalid(call(finance, "POST", path + "/" + move, "{}"), "version general.required");
        assertRefused(
                moveInvoice("/api/invoices/" + UUID.randomUUID(), move, 1),
                404,
                "general.not_found");

        addAccount("olga@example.com", "warehouse");
        var request = "{\"version\":1}";
        assertRefused(call(null, "POST", path + "/" + move, request), 401, "general.not_signed_in");
        for (var session : List.of(key, signIn("olga@example.com"))) {
            assertRefused(
                    call(session, "POST", path + "/" + move, request), 403, "general.not_allowed");
        }
        assertThat(shown(path).get("version").asLong()).isEqualTo(1);
    }

    private String draftDue(int days) throws Exception {
        return pathOf(
                createInvoice(
                        invoice(service("Montaż", "standard", 1, "10"))
                                .put("dueDate", TODAY.plusDays(days).toString())));
    }

    private static void addStandardRate(int days) {
        ADMIN.sql("insert into app.vat_rates values ('PL', 'standard', ?, 24.5)")
                .param(TODAY.plusDays(days))
                .update();
    }

    private static String number(int next) {
        return "INV-%d-%05d".formatted(TODAY.getYear(), next);
    }

    private static String sent(long version, int number, String gross) {
        return "{\"version\":%d,\"number\":\"%s\",\"grossTotal\":{\"amount\":\"%s\",\"currency\":\"PLN\"}}"
                .formatted(version, number(number), gross);
    }
}
