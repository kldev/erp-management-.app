package erp.invoicing;

import static org.assertj.core.api.Assertions.assertThat;

import erp.sales.OrdersSupport;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** An accountant next to the salesperson, and requests that create invoices. */
public abstract class InvoicesSupport extends OrdersSupport {

    public static final LocalDate TODAY = LocalDate.now(ZoneId.of("Europe/Warsaw"));

    protected UUID ewa;
    protected String finance;

    @BeforeEach
    protected void accountant() throws Exception {
        ewa = addAccount("ewa@example.com", "finance");
        finance = signIn("ewa@example.com");
    }

    protected HttpResponse<String> invoiceOrder(JsonNode order) throws Exception {
        return invoiceOrder(order.get("id").asString(), TODAY.plusDays(14).toString());
    }

    protected HttpResponse<String> invoiceOrder(String orderId, String dueDate) throws Exception {
        var body = JSON.createObjectNode().put("orderId", orderId).put("dueDate", dueDate);
        return call(finance, "POST", "/api/invoices/from-order", body.toString());
    }

    protected HttpResponse<String> createInvoice(ObjectNode invoice) throws Exception {
        return call(finance, "POST", "/api/invoices", invoice.toString());
    }

    /** Creates a draft and returns its path. */
    protected String draft(ObjectNode... lines) throws Exception {
        return pathOf(createInvoice(invoice(lines)));
    }

    public static String pathOf(HttpResponse<String> created) {
        assertThat(created.statusCode()).isEqualTo(201);
        return created.headers().firstValue("Location").orElseThrow();
    }

    protected JsonNode shown(String path) throws Exception {
        return json(call(finance, "GET", path));
    }

    protected HttpResponse<String> moveInvoice(String path, String move, long version)
            throws Exception {
        return call(finance, "POST", path + "/" + move, "{\"version\":" + version + "}");
    }

    /** As the database does it when an invoice is sent, but without the application. */
    public static void markSent(String path, String number, LocalDate issued, LocalDate due) {
        ADMIN.sql(
                        """
                        update app.invoices set status = 'sent', number = ?, issue_date = ?,
                            due_date = ?, buyer_kind = 'person', buyer_name = 'Anna Kopia',
                            buyer_street = 'Stara 1', buyer_postal_code = '30-002',
                            buyer_city = 'Kraków', buyer_country = 'PL', version = version + 1
                        where id = ?::uuid
                        """)
                .params(number, issued, due, idOf(path))
                .update();
    }

    public static String idOf(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }

    protected ObjectNode invoice(ObjectNode... lines) {
        return lines(lines)
                .put("customerId", customer.toString())
                .put("dueDate", TODAY.plusDays(14).toString());
    }

    public static ObjectNode service(
            String name, String vatCategory, Integer quantity, String price) {
        var line =
                JSON.createObjectNode()
                        .put("name", name)
                        .put("vatCategory", vatCategory)
                        .put("quantity", quantity);
        line.putObject("unitPrice").put("amount", price).put("currency", "PLN");
        return line;
    }
}
