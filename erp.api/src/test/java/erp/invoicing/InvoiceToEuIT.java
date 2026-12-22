package erp.invoicing;

import static org.assertj.core.api.Assertions.assertThat;

import erp.sales.CustomerRows;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** Invoices for goods that go to another EU country. */
class InvoiceToEuIT extends InvoicesSupport {

    @Test
    void aDraftHasThePolishVatAndWaitsForTheCheckOfTheNumber() throws Exception {
        customer = CustomerRows.addCompany("Bürobedarf Nord", "DE", "000000071");
        var path = pathOf(invoiceOrder(orderToBerlin()));

        var draft = shown(path);
        assertThat(draft.at("/totals/gross/amount").asString()).isEqualTo("1598.88");

        assertRefused(moveInvoice(path, "send", 1), 409, "invoice.vat_number_not_checked");
        assertThat(shown(path)).isEqualTo(draft);
        assertThat(rows("select number from app.invoices where number is not null")).isEmpty();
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

    private JsonNode orderToBerlin() throws Exception {
        var order = order(line(lamp, 10, null));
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
