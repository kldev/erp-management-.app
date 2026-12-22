package erp.sales;

import static org.assertj.core.api.Assertions.assertThat;

import erp.catalog.CatalogRows;
import erp.inventory.MovementHistory;
import erp.testing.Concurrently;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import org.junit.jupiter.api.RepeatedTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class OrderRacesIT extends OrdersSupport {

    private String warehouse;

    @RepeatedTest(5)
    void twentyOrdersTakeTheLastTenPieces() throws Exception {
        var product = productWithHistory(10);

        Callable<HttpResponse<String>> request = () -> create(order(line(product, 1, null)));

        var responses = Concurrently.run(Collections.nCopies(20, request));

        assertThat(responses).filteredOn(r -> r.statusCode() == 201).hasSize(10);
        assertThat(responses)
                .filteredOn(r -> r.statusCode() != 201)
                .hasSize(10)
                .allSatisfy(r -> assertRefused(r, 409, "stock.not_enough"));
        assertThat(rows("select number from app.orders")).hasSize(10);
        assertHistoryAddsUp(product, 0, 11);
    }

    /** Refused orders in between must not leave a gap either. */
    @RepeatedTest(5)
    void ordersCreatedAtOnceGetNumbersInARow() throws Exception {
        var calls = new ArrayList<Callable<HttpResponse<String>>>();
        for (var i = 0; i < 20; i++) {
            calls.add(() -> create(order(line(lamp, 1, null))));
            calls.add(() -> create(order(line(lamp, 1, null), line(chair, 6, null))));
        }

        var created = Concurrently.run(calls).stream().filter(r -> r.statusCode() == 201).toList();

        assertThat(created).hasSize(20);
        assertThat(created)
                .extracting(r -> Integer.parseInt(number(json(r)).substring("SO-2026-".length())))
                .containsExactlyInAnyOrder(
                        IntStream.rangeClosed(1, 20).boxed().toArray(Integer[]::new));
        assertThat(stockOfProduct(lamp)).isEqualTo(80);
    }

    /** Orders of the same products, given in opposite directions, while others give them back. */
    @RepeatedTest(5)
    void ordersOfTheSameProductsDoNotBlockEachOther() throws Exception {
        var first = productWithHistory(100);
        var second = productWithHistory(100);
        var toCancel = new ArrayList<JsonNode>();
        for (var i = 0; i < 20; i++) {
            toCancel.add(json(create(both(first, second, i))));
        }

        var calls = new ArrayList<Callable<HttpResponse<String>>>();
        for (var i = 0; i < 20; i++) {
            var cancelled = toCancel.get(i);
            var created = both(first, second, i + 1);
            calls.add(() -> move(cancelled, "cancel", 1));
            calls.add(() -> create(created));
        }
        var responses = Concurrently.run(calls);

        assertThat(responses).extracting(HttpResponse::statusCode).containsOnly(200, 201);
        assertHistoryAddsUp(first, 80, 61);
        assertHistoryAddsUp(second, 80, 61);
    }

    @RepeatedTest(10)
    void anOrderIsEitherShippedOrCancelled() throws Exception {
        var order = json(create(order(line(lamp, 30, null))));

        Callable<HttpResponse<String>> ship = () -> move(order, "ship", 1);
        Callable<HttpResponse<String>> cancel = () -> move(order, "cancel", 1);

        var responses = Concurrently.run(List.of(ship, cancel));

        var shipped = responses.getFirst().statusCode() == 200;
        assertVersion(responses.get(shipped ? 0 : 1), 2);
        // The slower one either read the order before the change or after it.
        var refused = responses.get(shipped ? 1 : 0);
        assertThat(refused.statusCode()).isEqualTo(409);
        assertThat(json(refused).get("code").asString())
                .isIn("general.stale_version", "order.not_pending");
        assertThat(rows("select status from app.orders"))
                .containsExactly(shipped ? "shipped" : "cancelled");
        assertThat(stockOfProduct(lamp)).isEqualTo(shipped ? 70 : 100);
    }

    @RepeatedTest(5)
    void goodsOfAnOrderCancelledManyTimesAtOnceComeBackOnce() throws Exception {
        var order = json(create(order(line(lamp, 30, null))));

        Callable<HttpResponse<String>> cancel = () -> move(order, "cancel", 1);

        var responses = Concurrently.run(Collections.nCopies(10, cancel));

        assertThat(responses)
                .filteredOn(r -> r.statusCode() != 200)
                .allSatisfy(r -> assertRefused(r, 409, "general.stale_version"));
        assertThat(responses)
                .filteredOn(r -> r.statusCode() == 200)
                .isNotEmpty()
                .allSatisfy(r -> assertVersion(r, 2));
        assertThat(stockOfProduct(lamp)).isEqualTo(100);
    }

    @RepeatedTest(5)
    void theSameRequestSentManyTimesAtOnceCreatesOneOrder() throws Exception {
        var requestKey = newKey();
        var body = order(line(lamp, 30, "10")).toString();
        Callable<HttpResponse<String>> request = () -> create(requestKey, body);

        var responses = Concurrently.run(Collections.nCopies(10, request));

        assertThat(responses).allSatisfy(r -> assertThat(r.statusCode()).isEqualTo(201));
        assertThat(responses)
                .extracting(HttpResponse::body)
                .containsOnly(responses.getFirst().body());
        assertThat(rows("select number from app.orders")).hasSize(1);
        assertThat(stockOfProduct(lamp)).isEqualTo(70);
    }

    private ObjectNode both(UUID first, UUID second, int i) {
        return i % 2 == 0
                ? order(line(first, 1, null), line(second, 1, null))
                : order(line(second, 1, null), line(first, 1, null));
    }

    /** Received with a movement, so its whole history can be checked. */
    private UUID productWithHistory(int quantity) throws Exception {
        var product =
                CatalogRows.addProduct(
                        "P-" + newKey().substring(0, 8),
                        "Produkt",
                        CatalogRows.addCategory(newKey()));
        if (warehouse == null) {
            addAccount("olga@example.com", "warehouse");
            warehouse = signIn("olga@example.com");
        }
        var response =
                call(
                        warehouse,
                        "POST",
                        "/api/stock/" + product + "/adjustments",
                        "{\"change\":%d,\"reason\":\"Count\"}".formatted(quantity));
        assertThat(response.statusCode()).isEqualTo(201);
        return product;
    }

    private static void assertHistoryAddsUp(UUID product, int quantity, int size) {
        var movements = MovementHistory.of(product);
        assertThat(movements).hasSize(size);
        assertThat(MovementHistory.firstMismatch(movements)).isEmpty();
        assertThat(movements.getLast().quantityAfter()).isEqualTo(quantity);
        assertThat(stockOfProduct(product)).isEqualTo(quantity);
    }
}
