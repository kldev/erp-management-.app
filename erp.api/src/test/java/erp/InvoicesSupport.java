package erp;

import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** An accountant next to the salesperson, and requests that create invoices. */
abstract class InvoicesSupport extends OrdersSupport {

    static final LocalDate TODAY = LocalDate.now(ZoneId.of("Europe/Warsaw"));

    UUID ewa;
    String finance;

    @BeforeEach
    void accountant() throws Exception {
        ewa = addAccount("ewa@example.com", "finance");
        finance = signIn("ewa@example.com");
    }

    HttpResponse<String> invoiceOrder(JsonNode order) throws Exception {
        return invoiceOrder(order.get("id").asString(), TODAY.plusDays(14).toString());
    }

    HttpResponse<String> invoiceOrder(String orderId, String dueDate) throws Exception {
        var body = JSON.createObjectNode().put("orderId", orderId).put("dueDate", dueDate);
        return call(finance, "POST", "/api/invoices/from-order", body.toString());
    }

    HttpResponse<String> createInvoice(ObjectNode invoice) throws Exception {
        return call(finance, "POST", "/api/invoices", invoice.toString());
    }

    ObjectNode invoice(ObjectNode... lines) {
        return lines(lines)
                .put("customerId", customer.toString())
                .put("dueDate", TODAY.plusDays(14).toString());
    }

    static ObjectNode service(String name, String vatCategory, Integer quantity, String price) {
        var line =
                JSON.createObjectNode()
                        .put("name", name)
                        .put("vatCategory", vatCategory)
                        .put("quantity", quantity);
        line.putObject("unitPrice").put("amount", price).put("currency", "PLN");
        return line;
    }
}
