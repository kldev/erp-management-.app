package erp.sales;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

class OrderReadIT extends OrdersSupport {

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
                        "netTotal":{"amount":"3509.73","currency":"PLN"},"exchangeRate":null,"createdByName":"piotr",\
                        "shippedAt":null,"deliveredAt":null,"cancelledAt":null,"invoice":null,\
                        "version":1}\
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

    /** Also for a person who may not see the order itself. */
    @Test
    void movementsOfGoodsNameTheirOrder() throws Exception {
        var order = json(create(order(line(lamp, 30, null))));
        move(order, "cancel", 1);
        addAccount("olga@example.com", "warehouse");

        var movements =
                json(call(signIn("olga@example.com"), "GET", "/api/stock/" + lamp + "/movements"));
        assertThat(movements.get("items")).hasSize(2);
        assertThat(movements.at("/items/0/type").asString()).isEqualTo("return");
        assertThat(movements.at("/items/1/type").asString()).isEqualTo("issue");
        for (var movement : movements.get("items")) {
            assertThat(movement.get("reason").isNull()).isTrue();
            assertThat(movement.at("/document/type").asString()).isEqualTo("order");
            assertThat(movement.at("/document/id").asString())
                    .isEqualTo(order.get("id").asString());
            assertThat(movement.at("/document/number").asString()).isEqualTo(number(order));
        }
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

    private List<String> listed(String query) throws Exception {
        return json(call(key, "GET", "/api/orders" + query))
                .get("items")
                .valueStream()
                .map(OrdersSupport::number)
                .toList();
    }
}
