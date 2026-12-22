package erp.invoicing;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.Concurrently;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import org.junit.jupiter.api.RepeatedTest;

class InvoiceRacesIT extends InvoicesSupport {

    /** The others learn why, and not only that something has changed. */
    @RepeatedTest(10)
    void anOrderInvoicedByManyPeopleAtOnceHasOneInvoice() throws Exception {
        var order = json(create(order(line(lamp, 1, null))));
        Callable<HttpResponse<String>> request = () -> invoiceOrder(order);

        var responses = Concurrently.run(Collections.nCopies(6, request));

        assertThat(responses).filteredOn(r -> r.statusCode() == 201).hasSize(1);
        assertThat(responses)
                .filteredOn(r -> r.statusCode() != 201)
                .hasSize(5)
                .allSatisfy(r -> assertRefused(r, 409, "invoice.order_already_invoiced"));
        assertThat(rows("select status from app.invoices")).containsExactly("draft");
        assertThat(rows("select version from app.orders")).containsExactly("2");
    }

    @RepeatedTest(20)
    void anOrderIsEitherInvoicedOrCancelled() throws Exception {
        var order = json(create(order(line(lamp, 30, null))));
        Callable<HttpResponse<String>> invoice = () -> invoiceOrder(order);
        Callable<HttpResponse<String>> cancel = () -> move(order, "cancel", 1);

        var responses = Concurrently.run(List.of(invoice, cancel));

        var invoiced = responses.getFirst().statusCode() == 201;
        // The slower one either read the order before the change or after it.
        var refused = responses.get(invoiced ? 1 : 0);
        assertThat(refused.statusCode()).isEqualTo(409);
        assertThat(json(refused).get("code").asString())
                .isIn(
                        "general.stale_version",
                        invoiced ? "order.has_active_invoice" : "invoice.order_cancelled");
        assertThat(rows("select status from app.orders"))
                .containsExactly(invoiced ? "pending" : "cancelled");
        assertThat(rows("select status from app.invoices")).hasSize(invoiced ? 1 : 0);
        assertThat(stockOfProduct(lamp)).isEqualTo(invoiced ? 70 : 100);
    }

    /** Refused ones in between must not leave a gap either. */
    @RepeatedTest(5)
    void invoicesSentAtOnceGetNumbersInARow() throws Exception {
        var calls = new ArrayList<Callable<HttpResponse<String>>>();
        for (var i = 0; i < 20; i++) {
            var sent = draft(service("Montaż", "standard", 1, "10"));
            var stale = draft(service("Montaż", "standard", 1, "10"));
            calls.add(() -> moveInvoice(sent, "send", 1));
            calls.add(() -> moveInvoice(stale, "send", 7));
        }

        var responses = Concurrently.run(calls);

        assertThat(responses).filteredOn(r -> r.statusCode() != 200).hasSize(20);
        assertThat(responses)
                .filteredOn(r -> r.statusCode() == 200)
                .extracting(r -> json(r).get("number").asString())
                .containsExactlyInAnyOrder(
                        IntStream.rangeClosed(1, 20)
                                .mapToObj(n -> "INV-%d-%05d".formatted(TODAY.getYear(), n))
                                .toArray(String[]::new));
        assertThat(rows("select last_number from app.document_numbers where kind = 'INV'"))
                .containsExactly("20");
    }

    @RepeatedTest(5)
    void anInvoiceSentManyTimesAtOnceHasOneNumber() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        Callable<HttpResponse<String>> send = () -> moveInvoice(path, "send", 1);

        var responses = Concurrently.run(Collections.nCopies(10, send));

        assertThat(responses)
                .filteredOn(r -> r.statusCode() != 200)
                .allSatisfy(r -> assertRefused(r, 409, "general.stale_version"));
        var sent = responses.stream().filter(r -> r.statusCode() == 200).toList();
        assertThat(sent)
                .isNotEmpty()
                .extracting(HttpResponse::body)
                .containsOnly(sent.getFirst().body());
        assertThat(rows("select last_number from app.document_numbers where kind = 'INV'"))
                .containsExactly("1");
        assertThat(rows("select operation from audit.change_log where table_name = 'invoices'"))
                .containsExactly("insert", "update");
    }

    /** What was sent is what the last successful change has left. */
    @RepeatedTest(10)
    void aDraftIsEitherSentOrChangedFirst() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        var changed = invoice(service("Montaż", "standard", 2, "10")).put("version", 1).toString();
        Callable<HttpResponse<String>> send = () -> moveInvoice(path, "send", 1);
        Callable<HttpResponse<String>> change = () -> call(finance, "PUT", path, changed);

        var responses = Concurrently.run(List.of(send, change));

        var sent = responses.getFirst().statusCode() == 200;
        var refused = responses.get(sent ? 1 : 0);
        assertThat(refused.statusCode()).isEqualTo(409);
        assertThat(json(refused).get("code").asString())
                .isIn("general.stale_version", "invoice.not_draft");
        var shown = shown(path);
        assertThat(shown.get("status").asString()).isEqualTo(sent ? "sent" : "draft");
        assertThat(shown.at("/lines/0/quantity").asInt()).isEqualTo(sent ? 1 : 2);
        assertThat(shown.at("/totals/gross/amount").asString()).isEqualTo(sent ? "12.30" : "24.60");
    }

    @RepeatedTest(10)
    void anInvoiceIsEitherPaidOrCancelled() throws Exception {
        var path = draft(service("Montaż", "standard", 1, "10"));
        moveInvoice(path, "send", 1);
        Callable<HttpResponse<String>> pay = () -> moveInvoice(path, "pay", 2);
        Callable<HttpResponse<String>> cancel = () -> moveInvoice(path, "cancel", 2);

        var responses = Concurrently.run(List.of(pay, cancel));

        var paid = responses.getFirst().statusCode() == 200;
        assertVersion(responses.get(paid ? 0 : 1), 3);
        var refused = responses.get(paid ? 1 : 0);
        assertThat(refused.statusCode()).isEqualTo(409);
        assertThat(json(refused).get("code").asString())
                .isIn("general.stale_version", paid ? "invoice.already_paid" : "invoice.not_sent");
        assertThat(shown(path).get("status").asString()).isEqualTo(paid ? "paid" : "cancelled");
    }
}
