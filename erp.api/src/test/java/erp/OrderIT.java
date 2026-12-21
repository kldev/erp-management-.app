package erp;

import static erp.CatalogRows.addCategory;
import static erp.CatalogRows.addProduct;
import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class OrderIT extends AccountsSupport {

    private UUID piotr;
    private String key;
    private UUID customer;
    private UUID lamp;
    private UUID chair;

    @BeforeEach
    void salespersonCustomerAndGoods() throws Exception {
        piotr = addAccount("piotr@example.com", "sales");
        key = signIn("piotr@example.com");
        customer = CustomerRows.addCompany("Biuro Plus", "PL", "1234563218");
        var category = addCategory("Biuro");
        lamp = addProduct("LMP-001", "Lampa biurkowa", category);
        chair = addProduct("KRZ-001", "Krzesło", category);
        fill(lamp, 100);
        fill(chair, 5);
    }

    @Test
    void createsAnOrderAndTakesTheGoods() throws Exception {
        var response = create(order(line(lamp, 30, "10"), line(chair, 1, null)));

        assertThat(response.statusCode()).isEqualTo(201);
        var created = json(response);
        var id = created.get("id").asString();
        assertThat(created.get("version").asLong()).isEqualTo(1);
        assertThat(created.get("number").asString()).matches("SO-[0-9]{4}-00001");
        assertThat(created.at("/netTotal/amount").asString()).isEqualTo("3639.72");
        assertThat(created.at("/netTotal/currency").asString()).isEqualTo("PLN");
        assertThat(response.headers().firstValue("Location")).contains("/api/orders/" + id);

        assertThat(
                        rows(
                                "select concat_ws('|', id, customer_id, status, pickup, street, postal_code,"
                                        + " city, country, created_by) from app.orders"))
                .containsExactly(
                        id + "|" + customer + "|pending|f|Długa 14|31-147|Kraków|PL|" + piotr);
        assertThat(
                        rows(
                                "select concat_ws('|', sku, product_name, vat_category, quantity, unit_price,"
                                        + " discount, net) from app.order_lines order by position"))
                .containsExactly(
                        "LMP-001|Lampa biurkowa|standard|30|129.99|10.00|3509.73",
                        "KRZ-001|Krzesło|standard|1|129.99|0.00|129.99");
        assertThat(stockOfProduct(lamp)).isEqualTo(70);
        assertThat(stockOfProduct(chair)).isEqualTo(4);
        assertThat(
                        rows(
                                "select concat_ws('|', type, change, quantity_after, document_type,"
                                        + " document_id, document_number, created_by)"
                                        + " from app.stock_movements where change = -30"))
                .containsExactly(
                        "issue|-30|70|order|%s|%s|%s"
                                .formatted(id, created.get("number").asString(), piotr));
    }

    @Test
    void aPickupIsAtTheWarehouse() throws Exception {
        assertThat(create(order(line(lamp, 1, "")).put("pickup", true)).statusCode())
                .isEqualTo(201);

        assertThat(rows("select concat_ws('|', pickup, street, city) from app.orders"))
                .containsExactly("t|Składowa 1|Kraków");
    }

    @Test
    void reportsAllErrorsAtOnce() throws Exception {
        assertInvalid(
                call(key, "POST", "/api/orders", "{}"),
                "Idempotency-Key general.required",
                "customerId general.required",
                "pickup general.required",
                "lines order.no_lines");

        var unknown = UUID.randomUUID();
        var wrong =
                order(
                                line(lamp, 0, "101"),
                                line(unknown, 1, "abc"),
                                line(lamp, 1, null),
                                line(null, null, null))
                        .put("customerId", unknown.toString());
        ((ObjectNode) wrong.get("deliveryAddress")).put("country", "DE").put("city", " ");
        assertInvalid(
                create(wrong),
                "customerId general.unknown_reference",
                "deliveryAddress.city general.required",
                "deliveryAddress.country tax.country_not_supported",
                "lines[0].quantity general.out_of_range",
                "lines[0].discount order.invalid_discount",
                "lines[1].productId general.unknown_reference",
                "lines[1].discount general.invalid_format",
                "lines[2].productId order.duplicate_product",
                "lines[3].productId general.required",
                "lines[3].quantity general.required");
        assertNothingHappened();
    }

    @Test
    void whatCannotBeReadIsRefusedWithItsField() throws Exception {
        assertInvalid(
                create("not-a-key", order(line(lamp, 1, null)).toString()),
                "Idempotency-Key general.invalid_format");
        assertInvalid(
                create(
                        newKey(),
                        order(line(lamp, 1, null)).toString().replace(lamp.toString(), "lamp")),
                "lines[0].productId general.invalid_format");
        assertInvalid(
                create(
                        newKey(),
                        order(line(lamp, 7, null))
                                .toString()
                                .replace("\"quantity\":7", "\"quantity\":1.5")),
                "lines[0].quantity general.invalid_format");
    }

    @Test
    void anInactiveCustomerOrProductIsRefused() throws Exception {
        ADMIN.sql("update app.products set active = false where id = ?").param(chair).update();
        assertRefused(
                create(order(line(lamp, 1, null), line(chair, 1, null))),
                409,
                "order.product_inactive");

        ADMIN.sql("update app.customers set active = false").update();
        assertRefused(create(order(line(lamp, 1, null))), 409, "order.customer_inactive");
        assertNothingHappened();
    }

    @Test
    void oneMissingProductLeavesNothingBehind() throws Exception {
        assertRefused(
                create(order(line(lamp, 30, null), line(chair, 6, null))), 409, "stock.not_enough");

        assertNothingHappened();
        assertThat(json(create(order(line(lamp, 1, null)))).get("number").asString())
                .endsWith("-00001");
    }

    @Test
    void aRepeatedRequestGivesTheSameAnswerWhateverHasHappenedSince() throws Exception {
        var requestKey = newKey();
        var body = order(line(lamp, 30, "10"), line(chair, 5, null)).toString();
        var first = create(requestKey, body);
        assertThat(first.statusCode()).isEqualTo(201);
        // Now none of this would be accepted, and the price is different.
        ADMIN.sql("update app.products set active = false, price = 1").update();
        ADMIN.sql("update app.customers set active = false").update();
        ADMIN.sql(
                        "update app.orders set status = 'cancelled', cancelled_at = now(),"
                                + " version = 2")
                .update();

        var second = create(requestKey, body);

        assertThat(second.statusCode()).isEqualTo(201);
        assertThat(second.body()).isEqualTo(first.body());
        assertThat(rows("select number from app.orders")).hasSize(1);
        assertThat(stockOfProduct(lamp)).isEqualTo(70);
    }

    @Test
    void aKeyWithOtherContentIsRefused() throws Exception {
        var requestKey = newKey();
        create(requestKey, order(line(lamp, 1, null)).toString());

        assertRefused(
                create(requestKey, order(line(lamp, 2, null)).toString()),
                409,
                "order.key_already_used");
        assertThat(stockOfProduct(lamp)).isEqualTo(99);
    }

    @Test
    void aRefusedRequestDoesNotUseUpItsKey() throws Exception {
        var requestKey = newKey();
        assertRefused(
                create(requestKey, order(line(chair, 6, null)).toString()),
                409,
                "stock.not_enough");

        assertThat(create(requestKey, order(line(chair, 5, null)).toString()).statusCode())
                .isEqualTo(201);
    }

    @Test
    void theSameKeyOfAnotherPersonIsAnotherOrder() throws Exception {
        addAccount("anna@example.com", "sales");
        var requestKey = newKey();
        var body = order(line(lamp, 1, null)).toString();
        var ofPiotr = json(create(requestKey, body));

        var ofAnna = json(create(signIn("anna@example.com"), requestKey, body));

        assertThat(ofAnna.get("id")).isNotEqualTo(ofPiotr.get("id"));
        assertThat(stockOfProduct(lamp)).isEqualTo(98);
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

    @Test
    void theOrderTakesThePriceOfItsMomentAndNotOfThePreview() throws Exception {
        var lines = lines(line(lamp, 2, null));
        assertThat(json(preview(lines)).at("/netTotal/amount").asString()).isEqualTo("259.98");
        ADMIN.sql("update app.products set price = 150").update();

        var created = json(create(order(line(lamp, 2, null))));

        assertThat(created.at("/netTotal/amount").asString()).isEqualTo("300.00");
    }

    @Test
    void aPreviewCountsAndSavesNothing() throws Exception {
        ADMIN.sql("update app.products set active = false where id = ?").param(chair).update();

        var response = preview(lines(line(chair, 6, null), line(lamp, 30, "10")));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body())
                .isEqualTo(
                        """
                        {"lines":[{"productId":"%s","sku":"KRZ-001","productName":"Krzesło",\
                        "unitPrice":{"amount":"129.99","currency":"PLN"},\
                        "net":{"amount":"779.94","currency":"PLN"},"stock":5,"active":false},\
                        {"productId":"%s","sku":"LMP-001","productName":"Lampa biurkowa",\
                        "unitPrice":{"amount":"129.99","currency":"PLN"},\
                        "net":{"amount":"3509.73","currency":"PLN"},"stock":100,"active":true}],\
                        "netTotal":{"amount":"4289.67","currency":"PLN"}}\
                        """
                                .formatted(chair, lamp));
        assertNothingHappened();
    }

    @Test
    void aPreviewReportsWrongLines() throws Exception {
        assertInvalid(call(key, "POST", "/api/orders/preview", "{}"), "lines order.no_lines");
        assertInvalid(
                preview(lines(line(UUID.randomUUID(), 0, "-1"))),
                "lines[0].productId general.unknown_reference",
                "lines[0].quantity general.out_of_range",
                "lines[0].discount order.invalid_discount");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/orders", "/api/orders/preview"})
    void onlySalesMayOrder(String path) throws Exception {
        assertRefused(call(null, "POST", path, "{}"), 401, "general.not_signed_in");
        for (var role : List.of("finance", "warehouse")) {
            addAccount(role + "@example.com", role);
            assertRefused(
                    call(signIn(role + "@example.com"), "POST", path, "{}"),
                    403,
                    "general.not_allowed");
        }
    }

    @Test
    void showsTheWholeOrder() throws Exception {
        var created = json(create(order(line(lamp, 30, "10"))));
        // The order keeps what it has copied and shows the current name of the customer.
        ADMIN.sql(
                        "update app.products set name = 'Other', sku = 'X-' || sku, price = 1, vat_category = 'zero'")
                .update();
        ADMIN.sql("update app.customers set name = 'Biuro Minus'").update();

        var shown = json(call(key, "GET", path(created)));

        assertThat(shown.get("createdAt").asString()).isNotEmpty();
        ((ObjectNode) shown).remove("createdAt");
        assertThat(shown.toString())
                .isEqualTo(
                        """
                        {"id":"%s","number":"%s","status":"pending","customerId":"%s",\
                        "customerName":"Biuro Minus","pickup":false,\
                        "deliveryAddress":{"street":"Długa 14","postalCode":"31-147","city":"Kraków",\
                        "country":"PL"},"lines":[{"productId":"%s","sku":"LMP-001",\
                        "productName":"Lampa biurkowa","vatCategory":"standard","quantity":30,\
                        "unitPrice":{"amount":"129.99","currency":"PLN"},"discount":"10.00",\
                        "net":{"amount":"3509.73","currency":"PLN"}}],\
                        "netTotal":{"amount":"3509.73","currency":"PLN"},"createdByName":"piotr",\
                        "shippedAt":null,"deliveredAt":null,"cancelledAt":null,"version":1}\
                        """
                                .formatted(
                                        created.get("id").asString(),
                                        created.get("number").asString(),
                                        customer,
                                        lamp));
    }

    @Test
    void listsFromTheNewestAndFilters() throws Exception {
        var first = json(create(order(line(lamp, 1, null))));
        var second = json(create(order(line(lamp, 2, null))));
        var jan = CustomerRows.addPerson("Jan Nowak");
        var third = json(create(order(line(lamp, 3, null)).put("customerId", jan.toString())));
        move(second, "ship", 1);

        assertThat(listed("")).containsExactly(number(third), number(second), number(first));
        assertThat(listed("?search=nowak")).containsExactly(number(third));
        assertThat(listed("?search=" + number(first).toLowerCase())).containsExactly(number(first));
        assertThat(listed("?search=%25")).isEmpty();
        assertThat(listed("?status=pending")).containsExactly(number(third), number(first));
        assertThat(listed("?customerId=" + customer))
                .containsExactly(number(second), number(first));
        assertThat(listed("?status=shipped&customerId=" + jan)).isEmpty();
        assertThat(json(call(key, "GET", "/api/orders?size=2")).get("hasMore").asBoolean())
                .isTrue();
        assertThat(listed("?size=2&page=1")).containsExactly(number(first));
        assertThat(
                        json(call(key, "GET", "/api/orders?status=shipped"))
                                .at("/items/0/netTotal/amount")
                                .asString())
                .isEqualTo("259.98");
    }

    @Test
    void refusesWrongFilters() throws Exception {
        assertInvalid(
                call(key, "GET", "/api/orders?status=draft"), "status general.invalid_format");
        assertInvalid(
                call(key, "GET", "/api/orders?customerId=x"), "customerId general.invalid_format");
        assertInvalid(call(key, "GET", "/api/orders?size=101"), "size general.out_of_range");
    }

    @Test
    void anOrderIsShippedAndThenDelivered() throws Exception {
        var order = json(create(order(line(lamp, 30, null))));
        // Open orders of an inactive customer go on.
        ADMIN.sql("update app.customers set active = false").update();

        assertVersion(move(order, "ship", 1), 2);
        assertVersion(move(order, "deliver", 2), 3);

        var shown = json(call(key, "GET", path(order)));
        assertThat(shown.get("status").asString()).isEqualTo("delivered");
        assertThat(shown.get("shippedAt").isNull()).isFalse();
        assertThat(shown.get("deliveredAt").isNull()).isFalse();
        assertThat(shown.get("cancelledAt").isNull()).isTrue();
        assertThat(stockOfProduct(lamp)).isEqualTo(70);
    }

    @Test
    void aCancelledOrderGivesItsGoodsBackOnce() throws Exception {
        var order = json(create(order(line(lamp, 30, null), line(chair, 5, null))));
        ADMIN.sql("update app.products set active = false").update();

        assertVersion(move(order, "cancel", 1), 2);
        assertVersion(move(order, "cancel", 1), 2);

        assertThat(stockOfProduct(lamp)).isEqualTo(100);
        assertThat(stockOfProduct(chair)).isEqualTo(5);
        assertThat(
                        rows(
                                "select type || change from app.stock_movements where product_id = '"
                                        + lamp
                                        + "' order by position"))
                .containsExactly("issue-30", "return30");
        assertThat(json(call(key, "GET", path(order))).get("cancelledAt").isNull()).isFalse();
    }

    /** Also with an old version, because the order is already where the person wants it. */
    @Test
    void aRepeatedMoveChangesNothing() throws Exception {
        var order = json(create(order(line(lamp, 1, null))));
        assertVersion(move(order, "ship", 1), 2);
        assertVersion(move(order, "ship", 1), 2);
        assertVersion(move(order, "deliver", 2), 3);
        assertVersion(move(order, "deliver", 1), 3);

        assertThat(rows("select operation from audit.change_log where table_name = 'orders'"))
                .containsExactly("insert", "update", "update");
    }

    @Test
    void aMoveThatIsNotAllowedIsRefused() throws Exception {
        var order = json(create(order(line(lamp, 30, null))));
        assertRefused(move(order, "deliver", 1), 409, "order.not_shipped");
        move(order, "ship", 1);
        assertRefused(move(order, "cancel", 2), 409, "order.not_pending");
        move(order, "deliver", 2);
        assertRefused(move(order, "ship", 3), 409, "order.not_pending");
        assertThat(stockOfProduct(lamp)).isEqualTo(70);

        var cancelled = json(create(order(line(lamp, 1, null))));
        move(cancelled, "cancel", 1);
        assertRefused(move(cancelled, "ship", 2), 409, "order.not_pending");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ship", "cancel"})
    void aMoveNeedsTheCurrentVersion(String move) throws Exception {
        var order = json(create(order(line(lamp, 30, null))));

        assertRefused(move(order, move, 7), 409, "general.stale_version");
        assertInvalid(
                call(key, "POST", path(order) + "/" + move, "{}"), "version general.required");
        assertThat(stockOfProduct(lamp)).isEqualTo(70);
    }

    @Test
    void anUnknownOrderIsNotFound() throws Exception {
        var unknown = "/api/orders/" + UUID.randomUUID();
        assertRefused(call(key, "GET", unknown), 404, "general.not_found");
        for (var move : List.of("ship", "deliver", "cancel")) {
            assertRefused(
                    call(key, "POST", unknown + "/" + move, "{\"version\":1}"),
                    404,
                    "general.not_found");
        }
    }

    @Test
    void financeOnlyReadsAndTheWarehouseSeesNothing() throws Exception {
        var order = json(create(order(line(lamp, 1, null))));
        addAccount("ewa@example.com", "finance");
        addAccount("olga@example.com", "warehouse");
        var ewa = signIn("ewa@example.com");
        var olga = signIn("olga@example.com");

        for (var path : List.of("/api/orders", path(order))) {
            assertThat(call(ewa, "GET", path).statusCode()).isEqualTo(200);
            assertRefused(call(olga, "GET", path), 403, "general.not_allowed");
            assertRefused(call(null, "GET", path), 401, "general.not_signed_in");
        }
        for (var move : List.of("ship", "deliver", "cancel")) {
            var path = path(order) + "/" + move;
            assertRefused(call(ewa, "POST", path, "{\"version\":1}"), 403, "general.not_allowed");
            assertRefused(
                    call(null, "POST", path, "{\"version\":1}"), 401, "general.not_signed_in");
        }
    }

    private HttpResponse<String> move(JsonNode order, String move, long version) throws Exception {
        return call(key, "POST", path(order) + "/" + move, "{\"version\":" + version + "}");
    }

    private static String path(JsonNode order) {
        return "/api/orders/" + order.get("id").asString();
    }

    private static String number(JsonNode order) {
        return order.get("number").asString();
    }

    private List<String> listed(String query) throws Exception {
        return json(call(key, "GET", "/api/orders" + query))
                .get("items")
                .valueStream()
                .map(OrderIT::number)
                .toList();
    }

    private HttpResponse<String> create(ObjectNode order) throws Exception {
        return create(newKey(), order.toString());
    }

    private HttpResponse<String> create(String requestKey, String body) throws Exception {
        return create(key, requestKey, body);
    }

    private HttpResponse<String> create(String session, String requestKey, String body)
            throws Exception {
        return send(
                request("POST", "/api/orders", body)
                        .header("Sec-Fetch-Site", "same-origin")
                        .header("Cookie", "erp.session=" + session)
                        .header("Idempotency-Key", requestKey));
    }

    private HttpResponse<String> preview(ObjectNode lines) throws Exception {
        return call(key, "POST", "/api/orders/preview", lines.toString());
    }

    private ObjectNode order(ObjectNode... lines) {
        var order = lines(lines).put("customerId", customer.toString()).put("pickup", false);
        order.putObject("deliveryAddress")
                .put("street", "Długa 14")
                .put("postalCode", "31-147")
                .put("city", "Kraków")
                .put("country", "PL");
        return order;
    }

    private static ObjectNode lines(ObjectNode... lines) {
        var body = JSON.createObjectNode();
        body.putArray("lines").addAll(List.of(lines));
        return body;
    }

    private static ObjectNode line(UUID product, Integer quantity, String discount) {
        return JSON.createObjectNode()
                .put("productId", product == null ? null : product.toString())
                .put("quantity", quantity)
                .put("discount", discount);
    }

    private static String newKey() {
        return UUID.randomUUID().toString();
    }

    private void assertNothingHappened() {
        assertThat(rows("select number from app.orders")).isEmpty();
        assertThat(rows("select type from app.stock_movements")).isEmpty();
        assertThat(stockOfProduct(lamp)).isEqualTo(100);
        assertThat(stockOfProduct(chair)).isEqualTo(5);
    }

    private static void fill(UUID product, int quantity) {
        ADMIN.sql("insert into app.stock_items values (?, ?)").params(product, quantity).update();
    }

    private static int stockOfProduct(UUID product) {
        return ADMIN.sql("select quantity from app.stock_items where product_id = ?")
                .param(product)
                .query(Integer.class)
                .single();
    }

    private static List<String> rows(String select) {
        return ADMIN.sql(select).query(String.class).list();
    }
}
