package erp.purchasing;

import static org.assertj.core.api.Assertions.assertThat;

import erp.catalog.CatalogRows;
import erp.inventory.MovementHistory;
import erp.sales.CustomerRows;
import erp.testing.Concurrently;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import tools.jackson.databind.node.ObjectNode;

class PurchaseRacesIT extends PurchasesSupport {

    private String olga;

    @BeforeEach
    void warehouseWorker() throws Exception {
        addAccount("olga@example.com", "warehouse");
        olga = signIn("olga@example.com");
    }

    @RepeatedTest(5)
    void theSameRequestSentManyTimesAtOnceCreatesOnePurchase() throws Exception {
        var requestKey = newKey();
        var body = purchase(line(lamp, 100, "80")).toString();
        Callable<HttpResponse<String>> request = () -> create(key, requestKey, body);

        var responses = Concurrently.run(Collections.nCopies(10, request));

        assertThat(responses).allSatisfy(r -> assertThat(r.statusCode()).isEqualTo(201));
        assertThat(responses)
                .extracting(HttpResponse::body)
                .containsOnly(responses.getFirst().body());
        assertThat(countPurchases()).isEqualTo(1);
        // The slower ones leave no gap in the numbers.
        assertThat(number(json(create(purchase(line(lamp, 1, "80")))))).endsWith("-00002");
    }

    /** Whoever is first decides what the key was used for. */
    @RepeatedTest(5)
    void oneKeyWithTwoContentsAtOnceCreatesOnePurchase() throws Exception {
        var requestKey = newKey();
        var one = purchase(line(lamp, 1, "80")).toString();
        var two = purchase(line(lamp, 2, "80")).toString();
        Callable<HttpResponse<String>> first = () -> create(key, requestKey, one);
        Callable<HttpResponse<String>> second = () -> create(key, requestKey, two);

        var responses = Concurrently.run(List.of(first, second));

        var firstWon = responses.getFirst().statusCode() == 201;
        assertThat(responses.get(firstWon ? 0 : 1).statusCode()).isEqualTo(201);
        assertRefused(responses.get(firstWon ? 1 : 0), 409, "purchase_order.key_already_used");
        assertThat(countPurchases()).isEqualTo(1);
    }

    @RepeatedTest(5)
    void goodsReceivedManyTimesAtOnceComeOnce() throws Exception {
        var path = approved(line(lamp, 100, "80"), line(chair, 3, "380"));
        Callable<HttpResponse<String>> receive = () -> move(olga, path, "receive", 3);

        var responses = Concurrently.run(Collections.nCopies(10, receive));

        // The slower ones either read the purchase before the change or after it.
        assertThat(responses)
                .filteredOn(r -> r.statusCode() != 200)
                .allSatisfy(r -> assertRefused(r, 409, "general.stale_version"));
        assertThat(responses)
                .filteredOn(r -> r.statusCode() == 200)
                .isNotEmpty()
                .allSatisfy(r -> assertVersion(r, 4));
        assertHistoryAddsUp(lamp, 100, 1);
        assertHistoryAddsUp(chair, 3, 1);
    }

    @RepeatedTest(20)
    void aPurchaseIsEitherReceivedOrCancelled() throws Exception {
        var path = approved(line(lamp, 100, "80"));
        Callable<HttpResponse<String>> receive = () -> move(olga, path, "receive", 3);
        Callable<HttpResponse<String>> cancel = () -> move(key, path, "cancel", 3);

        var responses = Concurrently.run(List.of(receive, cancel));

        var received = responses.getFirst().statusCode() == 200;
        assertVersion(responses.get(received ? 0 : 1), 4);
        assertRefusedWithOneOf(
                responses.get(received ? 1 : 0),
                received ? "purchase_order.already_received" : "purchase_order.not_approved");
        assertThat(shown(path).get("status").asString())
                .isEqualTo(received ? "received" : "cancelled");
        assertThat(stockOfProduct(lamp)).isEqualTo(received ? 100 : 0);
        assertThat(MovementHistory.of(lamp)).hasSize(received ? 1 : 0);
    }

    /** Nobody approves an amount they have not seen. */
    @RepeatedTest(10)
    void aDraftIsEitherSubmittedOrChangedFirst() throws Exception {
        var path = draft(line(lamp, 1, "80"));
        var changed = purchase(line(lamp, 2, "80"));
        Callable<HttpResponse<String>> submit = () -> move(key, path, "submit", 1);
        Callable<HttpResponse<String>> change = () -> change(key, path, 1, changed);

        var responses = Concurrently.run(List.of(submit, change));

        var submitted = responses.getFirst().statusCode() == 200;
        assertVersion(responses.get(submitted ? 0 : 1), 2);
        assertRefusedWithOneOf(responses.get(submitted ? 1 : 0), "purchase_order.not_draft");
        var shown = shown(path);
        assertThat(shown.get("status").asString()).isEqualTo(submitted ? "submitted" : "draft");
        assertThat(shown.at("/lines/0/quantity").asInt()).isEqualTo(submitted ? 1 : 2);
        assertThat(shown.at("/netTotal/amount").asString())
                .isEqualTo(submitted ? "80.00" : "160.00");
    }

    /** The same products, given in opposite directions. One of them has never been in stock. */
    @RepeatedTest(5)
    void receiptsAndOrdersOfTheSameProductsDoNotBlockEachOther() throws Exception {
        var fresh = CatalogRows.addProduct("BIU-001", "Biurko", CatalogRows.addCategory("Meble"));
        move(olga, approved(line(lamp, 100, "80"), line(chair, 100, "9")), "receive", 3);
        addAccount("piotr@example.com", "sales");
        var piotr = signIn("piotr@example.com");
        var customer = CustomerRows.addPerson("Anna Nowak");
        var calls = new ArrayList<Callable<HttpResponse<String>>>();
        for (var i = 0; i < 10; i++) {
            var there = approved(line(lamp, 1, "80"), line(fresh, 1, "9"), line(chair, 1, "380"));
            var back = approved(line(chair, 1, "380"), line(fresh, 1, "9"), line(lamp, 1, "80"));
            calls.add(() -> move(olga, there, "receive", 3));
            calls.add(() -> order(piotr, customer, chair, lamp));
            calls.add(() -> move(olga, back, "receive", 3));
            calls.add(() -> order(piotr, customer, lamp, chair));
        }

        var responses = Concurrently.run(calls);

        assertThat(responses).extracting(HttpResponse::statusCode).containsOnly(200, 201);
        assertHistoryAddsUp(lamp, 100, 41);
        assertHistoryAddsUp(chair, 100, 41);
        assertHistoryAddsUp(fresh, 20, 20);
    }

    private String approved(ObjectNode... lines) throws Exception {
        var path = draft(lines);
        assertVersion(move(key, path, "submit", 1), 2);
        assertVersion(move(key, path, "approve", 2), 3);
        return path;
    }

    /** One piece of each product, picked up by the customer. */
    private HttpResponse<String> order(String session, UUID customer, UUID... products)
            throws Exception {
        var order =
                JSON.createObjectNode()
                        .put("customerId", customer.toString())
                        .put("currency", "PLN");
        order.put("pickup", true);
        var lines = order.putArray("lines");
        for (var product : products) {
            lines.addObject().put("productId", product.toString()).put("quantity", 1);
        }
        return send(
                request("POST", "/api/orders", order.toString())
                        .header("Sec-Fetch-Site", "same-origin")
                        .header("Cookie", "erp.session=" + session)
                        .header("Idempotency-Key", newKey()));
    }

    /** The slower one either read the purchase before the change or after it. */
    private static void assertRefusedWithOneOf(HttpResponse<String> response, String afterChange) {
        assertThat(response.statusCode()).isEqualTo(409);
        assertThat(json(response).get("code").asString())
                .isIn("general.stale_version", afterChange);
    }

    private static void assertHistoryAddsUp(UUID product, int quantity, int size) {
        var movements = MovementHistory.of(product);
        assertThat(movements).hasSize(size);
        assertThat(MovementHistory.firstMismatch(movements)).isEmpty();
        assertThat(movements.getLast().quantityAfter()).isEqualTo(quantity);
        assertThat(stockOfProduct(product)).isEqualTo(quantity);
    }
}
