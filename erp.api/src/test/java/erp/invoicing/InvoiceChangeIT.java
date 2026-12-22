package erp.invoicing;

import static org.assertj.core.api.Assertions.assertThat;

import erp.sales.CustomerRows;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

class InvoiceChangeIT extends InvoicesSupport {

    @Test
    void aDraftWithoutAnOrderMayChangeCompletely() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        var jan = CustomerRows.addPerson("Jan Nowak");
        var changed =
                invoice(service("Dojazd", "reduced", 2, "50"), service("Montaż", "zero", 1, "5"))
                        .put("customerId", jan.toString())
                        .put("dueDate", "2020-01-31");

        assertVersion(change(path, 1, changed), 2);

        var shown = shown(path);
        assertThat(shown.at("/buyer/name").asString()).isEqualTo("Jan Nowak");
        // A draft may wait with a date that has passed, only sending refuses it.
        assertThat(shown.get("dueDate").asString()).isEqualTo("2020-01-31");
        assertThat(shown.get("overdue").asBoolean()).isFalse();
        assertThat(shown.get("lines").valueStream().map(line -> line.get("name").asString()))
                .containsExactly("Dojazd", "Montaż");
        assertThat(shown.at("/totals/gross/amount").asString()).isEqualTo("113.00");

        // The same again changes nothing, also with the old version.
        assertVersion(change(path, 1, changed), 2);
        assertThat(rows("select operation from audit.change_log where table_name = 'invoices'"))
                .containsExactly("insert", "update");
    }

    @Test
    void aCustomerDeactivatedLaterMayStay() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        ADMIN.sql("update app.customers set active = false").update();
        assertVersion(change(path, 1, invoice(service("Montaż", "standard", 2, "10"))), 2);

        var jan = CustomerRows.addPerson("Jan Nowak");
        ADMIN.sql("update app.customers set active = false").update();
        assertRefused(
                change(
                        path,
                        2,
                        invoice(service("Montaż", "standard", 2, "10"))
                                .put("customerId", jan.toString())),
                409,
                "invoice.customer_inactive");
    }

    @Test
    void anInvoiceFromAnOrderChangesOnlyItsDueDate() throws Exception {
        var path = pathOf(invoiceOrder(json(create(order(line(lamp, 30, "10"))))));

        assertRefused(
                change(path, 1, invoice(service("Montaż", "standard", 1, "10"))),
                409,
                "invoice.lines_from_order");
        assertVersion(changeDueDate(path, 1, TODAY.plusDays(30).toString()), 2);
        assertVersion(changeDueDate(path, 1, TODAY.plusDays(30).toString()), 2);

        var shown = shown(path);
        assertThat(shown.get("dueDate").asString()).isEqualTo(TODAY.plusDays(30).toString());
        assertThat(shown.at("/lines/0/sku").asString()).isEqualTo("LMP-001");
        assertThat(shown.at("/totals/gross/amount").asString()).isEqualTo("4316.97");
    }

    @Test
    void aDeletedDraftIsGoneAndItsOrderCanBeInvoicedAgain() throws Exception {
        var order = json(create(order(line(lamp, 1, null))));
        var path = pathOf(invoiceOrder(order));

        var deleted = call(finance, "DELETE", path + "?version=1");

        assertThat(deleted.statusCode()).isEqualTo(204);
        assertThat(deleted.body()).isEmpty();
        assertRefused(call(finance, "DELETE", path + "?version=1"), 404, "general.not_found");
        assertRefused(call(finance, "GET", path), 404, "general.not_found");
        assertThat(invoiceOrder(order).statusCode()).isEqualTo(201);
    }

    @Test
    void aSentInvoiceNeitherChangesNorDisappears() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        markSent(path, "INV-2026-00001", TODAY, TODAY.plusDays(14));

        assertRefused(
                change(path, 2, invoice(service("Dojazd", "standard", 1, "10"))),
                409,
                "invoice.not_draft");
        assertRefused(changeDueDate(path, 2, TODAY.toString()), 409, "invoice.not_draft");
        assertRefused(call(finance, "DELETE", path + "?version=2"), 409, "invoice.not_draft");
    }

    @Test
    void everyChangeNeedsTheCurrentVersion() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        var other = invoice(service("Dojazd", "standard", 1, "10"));

        assertRefused(change(path, 7, other), 409, "general.stale_version");
        assertRefused(changeDueDate(path, 7, "2030-01-01"), 409, "general.stale_version");
        assertRefused(call(finance, "DELETE", path + "?version=7"), 409, "general.stale_version");
        assertInvalid(call(finance, "DELETE", path), "version general.required");
        assertThat(shown(path).get("version").asLong()).isEqualTo(1);
    }

    @Test
    void reportsAllErrorsAtOnce() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));

        assertInvalid(
                call(finance, "PUT", path, "{}"),
                "version general.required",
                "customerId general.required",
                "currency general.required",
                "dueDate general.required",
                "lines invoice.no_lines");
        assertInvalid(
                change(
                        path,
                        1,
                        invoice(service("", "luxury", 0, "10"))
                                .put("customerId", UUID.randomUUID().toString())),
                "customerId general.unknown_reference",
                "lines[0].name general.required",
                "lines[0].vatCategory tax.unknown_category",
                "lines[0].quantity general.out_of_range");
        assertInvalid(
                call(finance, "PUT", path + "/due-date", "{}"),
                "version general.required",
                "dueDate general.required");
        assertInvalid(changeDueDate(path, 1, "0026-01-01"), "dueDate general.out_of_range");
    }

    @Test
    void anUnknownInvoiceIsNotFound() throws Exception {
        var unknown = "/api/invoices/" + UUID.randomUUID();
        assertRefused(
                change(unknown, 1, invoice(service("Montaż", "standard", 1, "10"))),
                404,
                "general.not_found");
        assertRefused(changeDueDate(unknown, 1, "2030-01-01"), 404, "general.not_found");
        assertRefused(call(finance, "DELETE", unknown + "?version=1"), 404, "general.not_found");
    }

    @Test
    void onlyFinanceMayChange() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        addAccount("olga@example.com", "warehouse");

        for (var session : List.of(key, signIn("olga@example.com"), "")) {
            var given = session.isEmpty() ? null : session;
            var status = session.isEmpty() ? 401 : 403;
            var code = session.isEmpty() ? "general.not_signed_in" : "general.not_allowed";
            assertRefused(call(given, "PUT", path, "{}"), status, code);
            assertRefused(call(given, "PUT", path + "/due-date", "{}"), status, code);
            assertRefused(call(given, "DELETE", path + "?version=1"), status, code);
        }
        assertThat(shown(path).get("version").asLong()).isEqualTo(1);
    }

    /** The lines come from a second query, and somebody may change them in between. */
    @Test
    void anInvoiceIsNeverShownWithLinesOfAnotherVersion() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        var writer =
                CompletableFuture.runAsync(() -> {
                    for (var version = 1; version <= 150; version++) {
                        // The day of the due date is always the number of pieces.
                        var pieces = version % 28 + 1;
                        var changed =
                                invoice(service("Montaż", "standard", pieces, "10"))
                                        .put("dueDate", LocalDate.of(2030, 1, pieces).toString());
                        try {
                            assertVersion(change(path, version, changed), version + 1);
                        } catch (Exception e) {
                            throw new IllegalStateException(e);
                        }
                    }
                });

        while (!writer.isDone()) {
            var shown = shown(path);
            if (shown.get("version").asLong() > 1) {
                assertThat(LocalDate.parse(shown.get("dueDate").asString()).getDayOfMonth())
                        .isEqualTo(shown.at("/lines/0/quantity").asInt());
            }
        }
        writer.join();
    }

    private HttpResponse<String> change(String path, long version, ObjectNode invoice)
            throws Exception {
        return call(finance, "PUT", path, invoice.put("version", version).toString());
    }

    private HttpResponse<String> changeDueDate(String path, long version, String dueDate)
            throws Exception {
        var body = JSON.createObjectNode().put("version", version).put("dueDate", dueDate);
        return call(finance, "PUT", path + "/due-date", body.toString());
    }
}
