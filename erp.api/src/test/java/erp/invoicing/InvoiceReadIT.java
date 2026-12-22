package erp.invoicing;

import static org.assertj.core.api.Assertions.assertThat;

import erp.sales.CustomerRows;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class InvoiceReadIT extends InvoicesSupport {

    @Test
    void showsADraftFromAnOrder() throws Exception {
        var order = json(create(order(line(lamp, 30, "10"))));
        var path = pathOf(invoiceOrder(order));

        var shown = shown(path);

        assertThat(shown.get("createdAt").asString()).isNotEmpty();
        ((ObjectNode) shown).remove("createdAt");
        assertThat(shown.toString())
                .isEqualTo(
                        """
                        {"id":"%s","number":null,"status":"draft","overdue":false,\
                        "order":{"id":"%s","number":"%s"},"customerId":"%s",\
                        "buyer":{"kind":"company","name":"Biuro Plus",\
                        "taxNumber":{"country":"PL","number":"1234563218"},\
                        "address":{"street":"Długa 1","postalCode":"30-001","city":"Kraków",\
                        "country":"PL"}},"deliveryCountry":"PL","vatNumberCheck":null,"issueDate":null,"dueDate":"%s",\
                        "lines":[{"sku":"LMP-001","name":"Lampa biurkowa",\
                        "vatCategory":"standard","quantity":30,\
                        "unitPrice":{"amount":"129.99","currency":"PLN"},"discount":"10.00",\
                        "net":{"amount":"3509.73","currency":"PLN"},"vatRate":"23.00",\
                        "vat":{"amount":"807.24","currency":"PLN"},\
                        "gross":{"amount":"4316.97","currency":"PLN"},"vatInPln":null}],\
                        "totals":{"net":{"amount":"3509.73","currency":"PLN"},\
                        "vat":{"amount":"807.24","currency":"PLN"},\
                        "gross":{"amount":"4316.97","currency":"PLN"},"vatInPln":null,\
                        "rates":[{"vatRate":"23.00","vatCountry":"PL","taxBasis":"domestic",\
                        "net":{"amount":"3509.73","currency":"PLN"},\
                        "vat":{"amount":"807.24","currency":"PLN"},\
                        "gross":{"amount":"4316.97","currency":"PLN"},"vatInPln":null}]},\
                        "expectedTotals":null,"exchangeRate":null,"evidence":[],\
                        "createdByName":"ewa","paidAt":null,"cancelledAt":null,"version":1}\
                        """
                                .formatted(
                                        idOf(path),
                                        order.get("id").asString(),
                                        number(order),
                                        customer,
                                        TODAY.plusDays(14)));
    }

    @Test
    void aSentInvoiceShowsItsOwnBuyer() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        ADMIN.sql("update app.customers set name = 'Biuro Minus'").update();
        assertThat(shown(path).at("/buyer/name").asString()).isEqualTo("Biuro Minus");

        markSent(path, "INV-2026-00001", TODAY.minusDays(10), TODAY.minusDays(1));

        var shown = shown(path);
        assertThat(shown.at("/buyer/name").asString()).isEqualTo("Anna Kopia");
        assertThat(shown.at("/buyer/taxNumber").isNull()).isTrue();
        assertThat(shown.at("/buyer/address/street").asString()).isEqualTo("Stara 1");
        assertThat(shown.get("number").asString()).isEqualTo("INV-2026-00001");
        assertThat(shown.get("issueDate").asString()).isEqualTo(TODAY.minusDays(10).toString());
        assertThat(shown.get("overdue").asBoolean()).isTrue();
        assertThat(shown.get("order").isNull()).isTrue();
        assertThat(shown.at("/lines/0/sku").isNull()).isTrue();
    }

    @Test
    void listsFromTheNewestAndFilters() throws Exception {
        var order = json(create(order(line(lamp, 1, null))));
        var fromOrder = pathOf(invoiceOrder(order));
        var late = draft(service("Montaż", "standard", 1, "10"));
        markSent(late, "INV-2026-00007", TODAY.minusDays(10), TODAY.minusDays(1));
        var onTime = draft(service("Montaż", "standard", 1, "10"));
        markSent(onTime, "INV-2026-00008", TODAY.minusDays(10), TODAY);
        var jan = CustomerRows.addPerson("Jan Nowak");
        var ofJan =
                pathOf(
                        createInvoice(
                                invoice(service("Montaż", "standard", 1, "20"))
                                        .put("customerId", jan.toString())));

        assertThat(listed("")).containsExactly(ofJan, onTime, late, fromOrder);
        assertThat(listed("?search=nowak")).containsExactly(ofJan);
        assertThat(listed("?search=inv-2026-00007")).containsExactly(late);
        assertThat(listed("?search=" + number(order))).containsExactly(fromOrder);
        // The name on a sent invoice counts, not the current one of the customer.
        assertThat(listed("?search=kopia")).containsExactly(onTime, late);
        assertThat(listed("?search=biuro")).containsExactly(fromOrder);
        assertThat(listed("?search=%25")).isEmpty();
        assertThat(listed("?status=draft")).containsExactly(ofJan, fromOrder);
        assertThat(listed("?overdue=true")).containsExactly(late);
        assertThat(listed("?overdue=false&status=sent")).containsExactly(onTime);
        assertThat(listed("?customerId=" + jan)).containsExactly(ofJan);
        assertThat(listed("?size=3&page=1")).containsExactly(fromOrder);
        assertThat(json(call(finance, "GET", "/api/invoices?size=3")).get("hasMore").asBoolean())
                .isTrue();
    }

    @Test
    void aListedInvoiceHasWhatThePersonNeeds() throws Exception {
        var order = json(create(order(line(lamp, 30, "10"))));
        var path = pathOf(invoiceOrder(order));

        assertThat(call(finance, "GET", "/api/invoices").body())
                .isEqualTo(
                        """
                        {"items":[{"id":"%s","number":null,"order":{"id":"%s","number":"%s"},\
                        "customerId":"%s","buyerName":"Biuro Plus","status":"draft",\
                        "overdue":false,"issueDate":null,"dueDate":"%s",\
                        "grossTotal":{"amount":"4316.97","currency":"PLN"}}],"hasMore":false}\
                        """
                                .formatted(
                                        idOf(path),
                                        order.get("id").asString(),
                                        number(order),
                                        customer,
                                        TODAY.plusDays(14)));
    }

    @Test
    void refusesWrongFilters() throws Exception {
        assertInvalid(
                call(finance, "GET", "/api/invoices?status=shipped"),
                "status general.invalid_format");
        assertInvalid(
                call(finance, "GET", "/api/invoices?overdue=maybe"),
                "overdue general.invalid_format");
        assertInvalid(call(finance, "GET", "/api/invoices?size=101"), "size general.out_of_range");
    }

    @Test
    void salesOnlyReadsAndTheWarehouseSeesNothing() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        addAccount("olga@example.com", "warehouse");
        var olga = signIn("olga@example.com");

        for (var read : List.of("/api/invoices", path)) {
            assertThat(call(key, "GET", read).statusCode()).isEqualTo(200);
            assertRefused(call(olga, "GET", read), 403, "general.not_allowed");
            assertRefused(call(null, "GET", read), 401, "general.not_signed_in");
        }
        assertRefused(
                call(finance, "GET", "/api/invoices/" + UUID.randomUUID()),
                404,
                "general.not_found");
    }

    private List<String> listed(String query) throws Exception {
        return json(call(finance, "GET", "/api/invoices" + query))
                .get("items")
                .valueStream()
                .map((JsonNode invoice) -> "/api/invoices/" + invoice.get("id").asString())
                .toList();
    }
}
