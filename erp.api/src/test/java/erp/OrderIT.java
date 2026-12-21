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
