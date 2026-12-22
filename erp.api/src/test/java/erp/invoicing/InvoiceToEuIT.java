package erp.invoicing;

import static erp.tax.RateRows.setRate;
import static erp.tax.VatNumberRows.addResult;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.sales.CustomerRows;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** Invoices for goods that go to another EU country. */
class InvoiceToEuIT extends InvoicesSupport {

    private static final String NUMBER = "000000071";

    @Test
    void aDraftHasThePolishVatAndWaitsForTheCheckOfTheNumber() throws Exception {
        germanCustomer();
        var path = pathOf(invoiceOrder(orderToBerlin()));

        var draft = shown(path);
        assertThat(draft.at("/totals/gross/amount").asString()).isEqualTo("1598.88");
        assertThat(draft.get("deliveryCountry").asString()).isEqualTo("DE");
        assertThat(draft.at("/vatNumberCheck/status").asString()).isEqualTo("not_checked");
        assertThat(draft.get("expectedTotals").isNull()).isTrue();

        assertRefused(moveInvoice(path, "send", 1), 409, "invoice.vat_number_not_checked");
        assertThat(shown(path)).isEqualTo(draft);
        assertThat(rows("select number from app.invoices where number is not null")).isEmpty();
    }

    @Test
    void aValidNumberGivesZero() throws Exception {
        germanCustomer();
        var path = pathOf(invoiceOrder(orderToBerlin()));
        addResult("DE", NUMBER, TODAY, true);

        // The draft stays as it was saved, and the card says how it would be sent.
        var draft = shown(path);
        assertThat(draft.at("/vatNumberCheck/status").asString()).isEqualTo("valid");
        assertThat(draft.at("/totals/gross/amount").asString()).isEqualTo("1598.88");
        assertThat(draft.at("/expectedTotals/gross/amount").asString()).isEqualTo("1299.90");

        var answer = json(moveInvoice(path, "send", 1));
        assertThat(answer.at("/grossTotal/amount").asString()).isEqualTo("1299.90");

        var sent = shown(path);
        assertThat(sent.get("totals")).isEqualTo(draft.get("expectedTotals"));
        assertThat(sent.at("/totals/vat/amount").asString()).isEqualTo("0.00");
        assertThat(sent.at("/totals/rates/0/vatRate").asString()).isEqualTo("0.00");
        assertThat(sent.at("/totals/rates/0/taxBasis").asString()).isEqualTo("intra_eu_supply");
        assertThat(sent.at("/totals/rates/0/vatCountry").asString()).isEqualTo("PL");
        assertThat(sent.at("/vatNumberCheck/status").asString()).isEqualTo("valid");
        assertThat(sent.at("/vatNumberCheck/source").asString()).isEqualTo("vies");
        assertThat(sent.get("expectedTotals").isNull()).isTrue();
    }

    @Test
    void anInvalidNumberGivesThePolishVat() throws Exception {
        germanCustomer();
        var path = pathOf(invoiceOrder(orderToBerlin()));
        addResult("DE", NUMBER, TODAY, false);
        assertThat(shown(path).get("expectedTotals").isNull()).isTrue();

        assertThat(moveInvoice(path, "send", 1).statusCode()).isEqualTo(200);

        var sent = shown(path);
        assertThat(sent.at("/totals/gross/amount").asString()).isEqualTo("1598.88");
        assertThat(sent.at("/totals/rates/0/taxBasis").asString()).isEqualTo("domestic");
        assertThat(sent.at("/vatNumberCheck/status").asString()).isEqualTo("invalid");
    }

    @Test
    void theInvoiceSaysWhoConfirmedTheNumberWithoutVies() throws Exception {
        germanCustomer();
        var path = pathOf(invoiceOrder(orderToBerlin()));
        var confirmed =
                call(
                        key,
                        "POST",
                        "/api/customers/" + customer + "/confirm-vat-number",
                        "{\"note\":\"Letter\",\"version\":1}");
        assertThat(confirmed.statusCode()).isEqualTo(200);

        assertThat(moveInvoice(path, "send", 1).statusCode()).isEqualTo(200);

        var sent = shown(path);
        assertThat(sent.at("/totals/vat/amount").asString()).isEqualTo("0.00");
        assertThat(sent.at("/vatNumberCheck/source").asString()).isEqualTo("manual");
        assertThat(sent.at("/vatNumberCheck/confirmedBy").asString()).isEqualTo("piotr");
        assertThat(sent.at("/vatNumberCheck/note").asString()).isEqualTo("Letter");
    }

    @Test
    void aResultOfYesterdayIsNotEnough() throws Exception {
        germanCustomer();
        addResult("DE", NUMBER, TODAY.minusDays(1), true);
        var path = pathOf(invoiceOrder(orderToBerlin()));

        assertRefused(moveInvoice(path, "send", 1), 409, "invoice.vat_number_not_checked");
    }

    /** Before sending another number needs its own check, and afterwards nothing changes. */
    @Test
    void whatCountsIsTheNumberAtTheMomentOfSending() throws Exception {
        germanCustomer();
        addResult("DE", NUMBER, TODAY, true);
        var path = pathOf(invoiceOrder(orderToBerlin()));
        changeNumber("000000088");

        assertRefused(moveInvoice(path, "send", 1), 409, "invoice.vat_number_not_checked");
        assertThat(shown(path).at("/vatNumberCheck/status").asString()).isEqualTo("not_checked");
        addResult("DE", "000000088", TODAY, true);
        assertThat(moveInvoice(path, "send", 1).statusCode()).isEqualTo(200);

        var sent = shown(path);
        changeNumber("000000096");
        assertThat(shown(path)).isEqualTo(sent);
        assertThat(sent.at("/buyer/taxNumber/number").asString()).isEqualTo("000000088");
    }

    @Test
    void inEuroTheVatInPlnIsZeroToo() throws Exception {
        germanCustomer();
        setRate("4.3000");
        addResult("DE", NUMBER, TODAY, true);
        var path = pathOf(invoiceOrder(orderToBerlin("EUR")));

        assertThat(moveInvoice(path, "send", 1).statusCode()).isEqualTo(200);

        var totals = shown(path).get("totals");
        assertThat(totals.get("gross")).isEqualTo(totals.get("net"));
        assertThat(totals.at("/gross/currency").asString()).isEqualTo("EUR");
        assertThat(totals.at("/vatInPln/amount").asString()).isEqualTo("0.00");
        assertThat(totals.at("/vatInPln/currency").asString()).isEqualTo("PLN");
    }

    /** What the customer collects stays in Poland, so its number does not matter. */
    @Test
    void aPickupHasThePolishVat() throws Exception {
        germanCustomer();
        addResult("DE", NUMBER, TODAY, true);
        var path =
                pathOf(invoiceOrder(json(create(order(line(lamp, 10, null)).put("pickup", true)))));

        assertThat(shown(path).get("vatNumberCheck").isNull()).isTrue();
        assertThat(moveInvoice(path, "send", 1).statusCode()).isEqualTo(200);
        assertThat(shown(path).at("/totals/gross/amount").asString()).isEqualTo("1598.88");
    }

    @Test
    void aCancelledDraftNeedsNoCheck() throws Exception {
        germanCustomer();
        var path = pathOf(invoiceOrder(orderToBerlin()));
        assertThat(moveInvoice(path, "cancel", 1).statusCode()).isEqualTo(200);

        assertThat(shown(path).get("vatNumberCheck").isNull()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"vat_rate = 23", "vat = 1, gross = net + 1", "tax_basis = 'other'"})
    void theTableRefusesAnotherVatOfSuchASale(String change) throws Exception {
        germanCustomer();
        addResult("DE", NUMBER, TODAY, true);
        pathOf(invoiceOrder(orderToBerlin()));
        assertThat(rows("select tax_basis from app.invoice_lines"))
                .containsExactly("intra_eu_supply");

        var update = ADMIN.sql("update app.invoice_lines set " + change);
        assertThatThrownBy(update::update).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aPolishCompanyPaysThePolishVatWhereverTheGoodsGo() throws Exception {
        var path = pathOf(invoiceOrder(orderToBerlin()));

        assertThat(moveInvoice(path, "send", 1).statusCode()).isEqualTo(200);

        assertThat(shown(path).at("/totals/vat/amount").asString()).isEqualTo("298.98");
        assertThat(
                        rows(
                                "select delivery_country || '|' || buyer_tax_country"
                                        + " from app.invoices"))
                .containsExactly("DE|PL");
    }

    @Test
    void aCompanyChangedToAPersonGetsNoInvoice() throws Exception {
        var first = orderToBerlin();
        var second = orderToBerlin();
        var path = pathOf(invoiceOrder(first));
        makePerson(customer);

        assertRefused(moveInvoice(path, "send", 1), 409, "tax.country_not_supported");
        assertRefused(invoiceOrder(second), 409, "tax.country_not_supported");
        assertThat(rows("select status from app.invoices")).containsExactly("draft");
    }

    /** What has been sent stays the same, whatever happens to the customer. */
    @Test
    void aSentInvoiceDoesNotLookAtTheCustomerAnyMore() throws Exception {
        var path = pathOf(invoiceOrder(orderToBerlin()));
        var sent = json(moveInvoice(path, "send", 1));
        makePerson(customer);

        assertThat(json(moveInvoice(path, "send", 1))).isEqualTo(sent);
    }

    private void germanCustomer() {
        customer = CustomerRows.addCompany("Bürobedarf Nord", "DE", NUMBER);
    }

    private void changeNumber(String number) {
        ADMIN.sql("update app.customers set tax_number = ?, version = version + 1 where id = ?")
                .params(number, customer)
                .update();
    }

    private JsonNode orderToBerlin() throws Exception {
        return orderToBerlin("PLN");
    }

    private JsonNode orderToBerlin(String currency) throws Exception {
        var order = order(line(lamp, 10, null)).put("currency", currency);
        ((ObjectNode) order.get("deliveryAddress"))
                .put("street", "Hafenstraße 12")
                .put("postalCode", "10115")
                .put("city", "Berlin")
                .put("country", "DE");
        var created = create(order);
        assertThat(created.statusCode()).isEqualTo(201);
        return json(created);
    }

    private static void makePerson(UUID customer) {
        ADMIN.sql(
                        "update app.customers set kind = 'person', tax_country = null,"
                                + " tax_number = null, version = version + 1 where id = ?")
                .param(customer)
                .update();
    }
}
