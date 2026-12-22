package erp.sales;

import static org.assertj.core.api.Assertions.assertThat;

import erp.catalog.CatalogRows;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.node.ObjectNode;

class OrderCreateIT extends OrdersSupport {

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
                "currency general.required",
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
        ((ObjectNode) wrong.get("deliveryAddress")).put("country", "CH").put("city", " ");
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
    void aRefusalNamesEveryLineThatIsMissingAndWhatIsLeft() throws Exception {
        var never =
                CatalogRows.addProduct("NEW-001", "Never in stock", CatalogRows.addCategory("New"));

        var response =
                create(order(line(chair, 6, null), line(lamp, 100, null), line(never, 1, null)));

        assertRefused(response, 409, "stock.not_enough");
        assertThat(json(response).get("errors").toString())
                .isEqualTo(
                        """
                        [{"field":"lines[0].quantity","code":"stock.not_enough","limit":5},\
                        {"field":"lines[2].quantity","code":"stock.not_enough","limit":0}]\
                        """);
        assertNothingHappened();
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
                        "netTotal":{"amount":"4289.67","currency":"PLN"},"exchangeRate":null}\
                        """
                                .formatted(chair, lamp));
        assertNothingHappened();
    }

    @Test
    void aPreviewReportsWrongLines() throws Exception {
        assertInvalid(
                call(key, "POST", "/api/orders/preview", "{}"),
                "currency general.required",
                "lines order.no_lines");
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

    private HttpResponse<String> preview(ObjectNode lines) throws Exception {
        return call(key, "POST", "/api/orders/preview", lines.toString());
    }

    private void assertNothingHappened() {
        assertThat(rows("select number from app.orders")).isEmpty();
        assertThat(rows("select type from app.stock_movements")).isEmpty();
        assertThat(stockOfProduct(lamp)).isEqualTo(100);
        assertThat(stockOfProduct(chair)).isEqualTo(5);
    }
}
