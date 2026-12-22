package erp.invoicing;

import static erp.tax.VatNumberRows.addResult;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.sales.CustomerRows;
import erp.testing.Concurrently;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import tools.jackson.databind.node.ObjectNode;

class ExportEvidenceIT extends InvoicesSupport {

    private static final String NUMBER = "000000071";

    @BeforeEach
    void germanCustomer() {
        customer = CustomerRows.addCompany("Bürobedarf Nord", "DE", NUMBER);
        addResult("DE", NUMBER, TODAY, true);
    }

    @Test
    void anInvoiceWaitsForEvidenceUntilItHasSome() throws Exception {
        var path = sentToBerlin();
        assertThat(waiting()).containsExactly(idOf(path));

        assertVersion(add(path, "cmr", " CMR 12/2026 ", 2), 3);

        var evidence = shown(path).get("evidence");
        assertThat(evidence).hasSize(1);
        assertThat(evidence.at("/0/kind").asString()).isEqualTo("cmr");
        assertThat(evidence.at("/0/documentNumber").asString()).isEqualTo("CMR 12/2026");
        assertThat(evidence.at("/0/documentDate").asString()).isEqualTo(TODAY.toString());
        assertThat(evidence.at("/0/addedByName").asString()).isEqualTo("ewa");
        assertThat(waiting()).isEmpty();

        // Its VAT, number and the rest stay.
        assertVersion(remove(path, evidence.at("/0/id").asString(), 3), 4);
        assertThat(shown(path).get("evidence")).isEmpty();
        assertThat(waiting()).containsExactly(idOf(path));

        assertThat(moveInvoice(path, "cancel", 4).statusCode()).isEqualTo(200);
        assertThat(waiting()).isEmpty();
    }

    @Test
    void aPaidInvoiceStillWaitsForEvidence() throws Exception {
        var path = sentToBerlin();
        assertThat(moveInvoice(path, "pay", 2).statusCode()).isEqualTo(200);
        assertThat(waiting()).containsExactly(idOf(path));

        assertVersion(add(path, "carrier_confirmation", "1", 3), 4);
        assertVersion(add(path, "buyer_confirmation", "1", 4), 5);

        assertThat(shown(path).get("evidence")).hasSize(2);
        assertThat(shown(path).get("status").asString()).isEqualTo("paid");
        assertThat(waiting()).isEmpty();
    }

    @Test
    void repeatedChangesDoNothing() throws Exception {
        var path = sentToBerlin();
        assertVersion(add(path, "cmr", "1", 2), 3);

        // Also with the old version.
        assertVersion(add(path, "cmr", "1", 2), 3);
        assertThat(shown(path).get("evidence")).hasSize(1);

        var id = shown(path).at("/evidence/0/id").asString();
        assertVersion(remove(path, id, 3), 4);
        assertVersion(remove(path, id, 3), 4);
    }

    @Test
    void onlyASentInvoiceWithZeroForTheEuTakesEvidence() throws Exception {
        var draft = pathOf(invoiceOrder(json(create(toBerlin()))));
        assertRefused(add(draft, "cmr", "1", 1), 409, "invoice.evidence_not_needed");

        var cancelled = sentToBerlin();
        assertVersion(add(cancelled, "cmr", "1", 2), 3);
        var id = shown(cancelled).at("/evidence/0/id").asString();
        moveInvoice(cancelled, "cancel", 3);
        assertRefused(add(cancelled, "cmr", "2", 4), 409, "invoice.evidence_not_needed");
        assertRefused(remove(cancelled, id, 4), 409, "invoice.evidence_not_needed");

        customer = CustomerRows.addCompany("Szkło", "PL", "5260250274");
        var polish = pathOf(invoiceOrder(json(create(toBerlin()))));
        assertThat(moveInvoice(polish, "send", 1).statusCode()).isEqualTo(200);
        assertRefused(add(polish, "cmr", "1", 2), 409, "invoice.evidence_not_needed");
        assertThat(waiting()).isEmpty();
    }

    @Test
    void refusesWrongData() throws Exception {
        var path = sentToBerlin();

        assertInvalid(
                call(finance, "POST", path + "/evidence", "{}"),
                "kind general.required",
                "documentNumber general.required",
                "documentDate general.required",
                "version general.required");
        assertInvalid(
                call(
                        finance,
                        "POST",
                        path + "/evidence",
                        evidence("cmr", "1", 2)
                                .put("documentDate", TODAY.plusDays(1).toString())
                                .toString()),
                "documentDate general.out_of_range");
        assertInvalid(
                call(finance, "POST", path + "/evidence/" + UUID.randomUUID() + "/remove", "{}"),
                "version general.required");
        assertInvalid(
                call(finance, "GET", "/api/invoices?evidenceMissing=maybe"),
                "evidenceMissing general.invalid_format");
    }

    @Test
    void refusesAnOldVersionAndAnUnknownInvoice() throws Exception {
        var path = sentToBerlin();
        assertRefused(add(path, "cmr", "1", 1), 409, "general.stale_version");
        assertVersion(add(path, "cmr", "1", 2), 3);
        var id = shown(path).at("/evidence/0/id").asString();
        assertRefused(remove(path, id, 2), 409, "general.stale_version");

        var unknown = "/api/invoices/" + UUID.randomUUID();
        assertRefused(add(unknown, "cmr", "1", 1), 404, "general.not_found");
        assertRefused(remove(unknown, id, 1), 404, "general.not_found");
    }

    /** Evidence of one invoice cannot be removed through another one. */
    @Test
    void evidenceBelongsToItsInvoice() throws Exception {
        var first = sentToBerlin();
        var second = sentToBerlin();
        add(first, "cmr", "1", 2);
        var id = shown(first).at("/evidence/0/id").asString();

        assertVersion(remove(second, id, 2), 2);

        assertThat(shown(first).get("evidence")).hasSize(1);
    }

    @Test
    void onlyFinanceChangesEvidence() throws Exception {
        var path = sentToBerlin();
        var anId = UUID.randomUUID().toString();
        finance = key;
        assertRefused(add(path, "cmr", "1", 2), 403, "general.not_allowed");
        assertRefused(remove(path, anId, 2), 403, "general.not_allowed");

        finance = null;
        assertRefused(add(path, "cmr", "1", 2), 401, "general.not_signed_in");
        assertRefused(remove(path, anId, 2), 401, "general.not_signed_in");
    }

    @Test
    void theHistoryHasBothChanges() throws Exception {
        var path = sentToBerlin();
        add(path, "cmr", "CMR 1", 2);
        remove(path, shown(path).at("/evidence/0/id").asString(), 3);

        assertThat(
                        rows(
                                "select concat_ws('|', operation, changes #>> '{document_number,old}',"
                                        + " changes #>> '{document_number,new}', actor_id)"
                                        + " from audit.change_log where table_name = 'export_evidence'"
                                        + " order by id"))
                .containsExactly("insert|CMR 1|" + ewa, "delete|CMR 1|" + ewa);
    }

    @RepeatedTest(10)
    void aCancelledInvoiceGetsNoEvidenceAtTheSameMoment() throws Exception {
        var path = sentToBerlin();
        Callable<HttpResponse<String>> add = () -> add(path, "cmr", "1", 2);
        Callable<HttpResponse<String>> cancel = () -> moveInvoice(path, "cancel", 2);

        var responses = Concurrently.run(List.of(add, cancel));

        assertThat(responses)
                .extracting(HttpResponse::statusCode)
                .containsExactlyInAnyOrder(200, 409);
        var added = responses.getFirst().statusCode() == 200;
        var shown = shown(path);
        assertThat(shown.get("status").asString()).isEqualTo(added ? "sent" : "cancelled");
        assertThat(shown.get("evidence")).hasSize(added ? 1 : 0);
    }

    @Test
    void theTableKeepsEachDocumentOnce() throws Exception {
        var path = sentToBerlin();
        add(path, "cmr", "1", 2);

        var copy =
                ADMIN.sql(
                        "insert into app.export_evidence"
                                + " (id, invoice_id, kind, document_number, document_date, added_by)"
                                + " select gen_random_uuid(), invoice_id, kind, document_number,"
                                + " document_date, added_by from app.export_evidence");
        assertThatThrownBy(copy::update).isInstanceOf(DataIntegrityViolationException.class);
    }

    private String sentToBerlin() throws Exception {
        var path = pathOf(invoiceOrder(json(create(toBerlin()))));
        assertThat(moveInvoice(path, "send", 1).statusCode()).isEqualTo(200);
        return path;
    }

    private ObjectNode toBerlin() {
        var order = order(line(lamp, 10, null));
        ((ObjectNode) order.get("deliveryAddress"))
                .put("street", "Hafenstraße 12")
                .put("postalCode", "10115")
                .put("city", "Berlin")
                .put("country", "DE");
        return order;
    }

    private HttpResponse<String> add(String path, String kind, String number, long version)
            throws Exception {
        return call(
                finance, "POST", path + "/evidence", evidence(kind, number, version).toString());
    }

    private HttpResponse<String> remove(String path, String id, long version) throws Exception {
        return call(
                finance,
                "POST",
                path + "/evidence/" + id + "/remove",
                "{\"version\":" + version + "}");
    }

    private static ObjectNode evidence(String kind, String number, long version) {
        return JSON.createObjectNode()
                .put("kind", kind)
                .put("documentNumber", number)
                .put("documentDate", TODAY.toString())
                .put("version", version);
    }

    private List<String> waiting() throws Exception {
        return json(call(finance, "GET", "/api/invoices?evidenceMissing=true"))
                .get("items")
                .valueStream()
                .map(invoice -> invoice.get("id").asString())
                .toList();
    }
}
