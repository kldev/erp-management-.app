package erp.reports;

import static org.assertj.core.api.Assertions.assertThat;

import erp.invoicing.InvoicesSupport;
import erp.purchasing.SupplierRows;
import erp.sales.CustomerRows;
import erp.tax.VatNumberRows;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class DashboardIT extends InvoicesSupport {

    /** Each tile that is a number, with the list it leads to. */
    private static final Map<String, String> LISTS =
            Map.of(
                    "ordersToShip", "/api/orders?status=pending",
                    "productsLowOnStock", "/api/products?lowStock=true",
                    "purchasesToApprove", "/api/purchases?status=submitted",
                    "purchasesToReceive", "/api/purchases?status=approved",
                    "ordersToInvoice", "/api/orders?invoiced=false",
                    "invoiceDrafts", "/api/invoices?status=draft",
                    "invoicesWithoutEvidence", "/api/invoices?evidenceMissing=true");

    @ParameterizedTest
    @CsvSource({
        "administrator, ordersToShip productsLowOnStock purchasesToApprove purchasesToReceive"
                + " ordersToInvoice invoiceDrafts overdueInvoices invoicesWithoutEvidence salesThisMonth",
        "sales, ordersToShip productsLowOnStock overdueInvoices",
        "warehouse, productsLowOnStock purchasesToReceive",
        "purchasing, productsLowOnStock purchasesToApprove",
        "finance, ordersToInvoice invoiceDrafts overdueInvoices invoicesWithoutEvidence salesThisMonth",
        "hr, ''"
    })
    void everyRoleGetsItsOwnTiles(String role, String tiles) throws Exception {
        addAccount("adam@example.com", role);

        var dashboard = dashboard(signIn("adam@example.com"));

        assertThat(
                        dashboard.properties().stream()
                                .filter(tile -> !tile.getValue().isNull())
                                .map(Map.Entry::getKey))
                .containsExactlyElementsOf(tiles.isEmpty() ? List.of() : List.of(tiles.split(" ")));
    }

    @Test
    void theNumbersAreThoseOfTheLists() throws Exception {
        addAccount("adam@example.com", "administrator");
        var admin = signIn("adam@example.com");
        purchases(admin);
        ordersAndInvoices();
        // Five chairs are not more than the threshold.
        ADMIN.sql("update app.products set low_stock_threshold = 5 where id = ?")
                .param(chair)
                .update();

        var dashboard = dashboard(admin);

        var expected =
                Map.of(
                        "ordersToShip", 4,
                        "productsLowOnStock", 1,
                        "purchasesToApprove", 2,
                        "purchasesToReceive", 1,
                        "ordersToInvoice", 3,
                        "invoiceDrafts", 1,
                        "invoicesWithoutEvidence", 1);
        for (var list : LISTS.entrySet()) {
            var tile = list.getKey();
            assertThat(dashboard.get(tile).asInt()).as(tile).isEqualTo(expected.get(tile));
            assertThat(json(call(admin, "GET", list.getValue())).get("items"))
                    .as(tile)
                    .hasSize(expected.get(tile));
        }

        // 123.00 and 24.60 gross. The invoice due today is not late.
        assertThat(dashboard.at("/overdueInvoices/count").asInt()).isEqualTo(2);
        assertThat(dashboard.at("/overdueInvoices/gross/amount").asString()).isEqualTo("147.60");
        assertThat(json(call(admin, "GET", "/api/invoices?overdue=true")).get("items")).hasSize(2);
    }

    @Test
    void salesAreThoseOfTheCurrentMonth() throws Exception {
        var first = TODAY.withDayOfMonth(1);
        markSent(draft(service("Dojazd", "standard", 1, "100.00")), "INV-1", first, TODAY);
        markSent(
                draft(service("Dojazd", "standard", 1, "7.00")),
                "INV-2",
                first.minusDays(1),
                TODAY);

        var sales = dashboard(finance).get("salesThisMonth");

        assertThat(sales.get("amount").asString()).isEqualTo("100.00");
        assertThat(sales.get("currency").asString()).isEqualTo("PLN");
    }

    /** One draft, two submitted by the same person who looks, and one approved. */
    private void purchases(String admin) throws Exception {
        var supplier = SupplierRows.addSupplier("Światło", "1234563218");
        for (var moves : List.of(0, 1, 1, 2)) {
            var line = line(lamp, 1, null);
            line.remove("discount");
            line.putObject("unitCost").put("amount", "80").put("currency", "PLN");
            var body = lines(line).put("supplierId", supplier.toString());
            var created =
                    send(
                            request("POST", "/api/purchases", body.toString())
                                    .header("Sec-Fetch-Site", "same-origin")
                                    .header("Cookie", "erp.session=" + admin)
                                    .header("Idempotency-Key", newKey()));
            assertThat(created.statusCode()).as(created.body()).isEqualTo(201);
            var path = "/api/purchases/" + json(created).get("id").asString();
            for (var move : List.of("submit", "approve").subList(0, moves)) {
                var version = move.equals("submit") ? 1 : 2;
                var moved = call(admin, "POST", path + "/" + move, "{\"version\":" + version + "}");
                assertThat(moved.statusCode()).as(moved.body()).isEqualTo(200);
            }
        }
    }

    private void ordersAndInvoices() throws Exception {
        // Waits for shipping and for an invoice.
        json(create(order(line(lamp, 1, null))));
        json(create(order(line(lamp, 1, null))));
        // Waits only for an invoice.
        move(json(create(order(line(lamp, 1, null)))), "ship", 1);
        // Waits for nothing.
        move(json(create(order(line(lamp, 1, null)))), "cancel", 1);
        // Has a draft, so it waits only for shipping.
        pathOf(invoiceOrder(json(create(order(line(lamp, 1, null))))));

        overdue(1, "100.00");
        overdue(40, "20.00");
        overdue(0, "5000.00");

        customer = CustomerRows.addCompany("Bürobedarf Nord", "DE", "123456788");
        VatNumberRows.addResult("DE", "123456788", TODAY, true);
        var abroad = order(line(lamp, 1, null));
        ((ObjectNode) abroad.get("deliveryAddress"))
                .put("postalCode", "10115")
                .put("city", "Berlin")
                .put("country", "DE");
        var sent = moveInvoice(pathOf(invoiceOrder(json(create(abroad)))), "send", 1);
        assertThat(sent.statusCode()).as(sent.body()).isEqualTo(200);
    }

    private void overdue(int days, String net) throws Exception {
        var path = draft(service("Dojazd", "standard", 1, net));
        markSent(path, "INV-" + days, TODAY.minusDays(days + 14), TODAY.minusDays(days));
    }

    private JsonNode dashboard(String session) throws Exception {
        var response = call(session, "GET", "/api/dashboard");
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return json(response);
    }
}
