package erp.sales;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class OrderStatusIT extends OrdersSupport {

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
}
