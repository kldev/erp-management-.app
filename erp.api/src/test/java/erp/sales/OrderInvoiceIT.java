package erp.sales;

import static org.assertj.core.api.Assertions.assertThat;

import erp.invoicing.InvoicesSupport;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** What an order knows about its invoice. */
class OrderInvoiceIT extends InvoicesSupport {

    @Test
    void anOrderShowsItsActiveInvoice() throws Exception {
        var order = json(create(order(line(lamp, 1, null))));
        assertThat(invoiceOf(order).isNull()).isTrue();

        var path = pathOf(invoiceOrder(order));
        assertThat(invoiceOf(order).toString())
                .isEqualTo(
                        "{\"id\":\"%s\",\"number\":null,\"status\":\"draft\"}"
                                .formatted(idOf(path)));

        moveInvoice(path, "send", 1);
        assertThat(invoiceOf(order).toString())
                .isEqualTo(
                        "{\"id\":\"%s\",\"number\":\"INV-%d-00001\",\"status\":\"sent\"}"
                                .formatted(idOf(path), TODAY.getYear()));

        moveInvoice(path, "cancel", 2);
        assertThat(invoiceOf(order).isNull()).isTrue();
        var second = pathOf(invoiceOrder(order));
        assertThat(invoiceOf(order).get("id").asString()).isEqualTo(idOf(second));
    }

    @Test
    void anInvoicedOrderCannotBeCancelledUntilItsInvoiceIsGone() throws Exception {
        var order = json(create(order(line(lamp, 30, null))));
        var draft = pathOf(invoiceOrder(order));
        assertRefused(move(order, "cancel", 2), 409, "order.has_active_invoice");
        call(finance, "DELETE", draft + "?version=1");

        var sent = pathOf(invoiceOrder(order));
        moveInvoice(sent, "send", 1);
        assertRefused(move(order, "cancel", 3), 409, "order.has_active_invoice");
        assertThat(stockOfProduct(lamp)).isEqualTo(70);

        moveInvoice(sent, "cancel", 2);
        assertVersion(move(order, "cancel", 3), 4);
        assertThat(stockOfProduct(lamp)).isEqualTo(100);
    }

    @Test
    void anInvoicedOrderIsStillShippedAndDelivered() throws Exception {
        var order = json(create(order(line(lamp, 1, null))));
        invoiceOrder(order);

        // Creating the invoice has changed the version of the order.
        assertRefused(move(order, "ship", 1), 409, "general.stale_version");
        assertVersion(move(order, "ship", 2), 3);
        assertVersion(move(order, "deliver", 3), 4);
    }

    @Test
    void listsWhatIsInvoicedAndWhatStillNeedsAnInvoice() throws Exception {
        var plain = json(create(order(line(lamp, 1, null))));
        var cancelled = json(create(order(line(lamp, 1, null))));
        move(cancelled, "cancel", 1);
        var drafted = json(create(order(line(lamp, 1, null))));
        invoiceOrder(drafted);
        var again = json(create(order(line(lamp, 1, null))));
        moveInvoice(pathOf(invoiceOrder(again)), "cancel", 1);

        assertThat(listed("?invoiced=false")).containsExactly(number(again), number(plain));
        assertThat(listed("?invoiced=true")).containsExactly(number(drafted));
        assertThat(listed(""))
                .containsExactly(number(again), number(drafted), number(cancelled), number(plain));
        assertThat(listed("?invoiced=false&status=cancelled")).isEmpty();
        assertInvalid(
                call(key, "GET", "/api/orders?invoiced=maybe"), "invoiced general.invalid_format");
    }

    private JsonNode invoiceOf(JsonNode order) throws Exception {
        return json(call(key, "GET", path(order))).get("invoice");
    }

    private List<String> listed(String query) throws Exception {
        return json(call(key, "GET", "/api/orders" + query))
                .get("items")
                .valueStream()
                .map(OrdersSupport::number)
                .toList();
    }
}
