package erp.sales;

import static erp.tax.RateRows.removeRate;
import static erp.tax.RateRows.setRate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import tools.jackson.databind.node.ObjectNode;

class OrderInEuroIT extends OrdersSupport {

    @Test
    void pricesAreConvertedAndTheRateStaysOnTheOrder() throws Exception {
        var published = setRate("4.3000");
        var euro = euro(line(lamp, 30, "10"));

        var preview = json(preview(euro));
        var response = create(euro);

        var rate =
                "{\"rate\":\"4.3000\",\"table\":\"246/A/NBP/2026\",\"date\":\"" + published + "\"}";
        assertThat(preview.at("/lines/0/unitPrice").toString()).isEqualTo(amount("30.23"));
        assertThat(preview.at("/netTotal").toString()).isEqualTo(amount("816.21"));
        assertThat(preview.at("/exchangeRate").toString()).isEqualTo(rate);
        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(json(response).at("/netTotal").toString()).isEqualTo(amount("816.21"));

        // Another rate comes the next day.
        setRate("5.0000");
        var order = json(call(key, "GET", path(json(response))));
        assertThat(order.at("/lines/0/unitPrice").toString()).isEqualTo(amount("30.23"));
        assertThat(order.at("/netTotal").toString()).isEqualTo(amount("816.21"));
        assertThat(order.at("/exchangeRate").toString()).isEqualTo(rate);
        assertThat(json(call(key, "GET", "/api/orders")).at("/items/0/netTotal").toString())
                .isEqualTo(amount("816.21"));
    }

    @Test
    void withoutARateNothingHappensAndPlnStillWorks() throws Exception {
        removeRate();
        var euro = euro(line(lamp, 1, null));

        assertRefused(preview(euro), 409, "tax.exchange_rate_missing");
        assertRefused(create(euro), 409, "tax.exchange_rate_missing");

        assertThat(stockOfProduct(lamp)).isEqualTo(100);
        var inPln = create(order(line(lamp, 1, null)));
        assertThat(inPln.statusCode()).isEqualTo(201);
        assertThat(number(json(inPln))).endsWith("-00001");
    }

    /** A person can do something about them, and only wait for a rate. */
    @Test
    void otherRefusalsComeBeforeAMissingRate() throws Exception {
        ADMIN.sql("update app.products set active = false where id = ?").param(chair).update();

        assertRefused(create(euro(line(chair, 1, null))), 409, "order.product_inactive");
    }

    @Test
    void aRepeatedRequestGivesTheFirstOrderWhateverTheRate() throws Exception {
        setRate("4.3000");
        var requestKey = newKey();
        var body = euro(line(lamp, 30, "10"));
        var first = create(requestKey, body.toString());

        setRate("5.0000");
        assertThat(create(requestKey, body.toString()).body()).isEqualTo(first.body());
        removeRate();
        assertThat(create(requestKey, body.toString()).body()).isEqualTo(first.body());

        assertRefused(
                create(requestKey, body.put("currency", "PLN").toString()),
                409,
                "order.key_already_used");
        assertThat(stockOfProduct(lamp)).isEqualTo(70);
    }

    @Test
    void anotherCurrencyIsNotSupported() throws Exception {
        var order = order(line(lamp, 1, null)).put("currency", "USD");

        assertInvalid(create(order), "currency general.currency_not_supported");
        assertInvalid(preview(order), "currency general.currency_not_supported");
    }

    @Test
    void historyHasTheRate() throws Exception {
        setRate("4.3000");
        create(euro(line(lamp, 1, null)));

        assertThat(
                        rows(
                                "select changes #>> '{exchange_rate,new}' from audit.change_log"
                                        + " where table_name = 'orders'"))
                .containsExactly("4.3000");
    }

    @ParameterizedTest
    @ValueSource(strings = {"exchange_rate", "exchange_rate_table", "exchange_rate_date"})
    void aRateIsWholeOrAbsent(String column) throws Exception {
        setRate("4.3000");
        create(euro(line(lamp, 1, null)));

        assertThatThrownBy(() ->
                        ADMIN.sql(
                                        """
                                        insert into app.orders
                                        select (jsonb_populate_record(orders, jsonb_build_object(
                                            'id', gen_random_uuid(), 'number', 'X',
                                            'request_key', gen_random_uuid(), '%s', null))).*
                                        from app.orders orders
                                        """
                                                .formatted(column))
                                .update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_order_exchange_rate");
        assertThatThrownBy(() ->
                        ADMIN.sql("update app.orders set " + column + " = " + column).update())
                .hasMessageContaining("The content of an order never changes");
    }

    private ObjectNode euro(ObjectNode... lines) {
        return order(lines).put("currency", "EUR");
    }

    private HttpResponse<String> preview(ObjectNode order) throws Exception {
        var body = JSON.createObjectNode();
        body.set("currency", order.get("currency"));
        body.set("lines", order.get("lines"));
        return call(key, "POST", "/api/orders/preview", body.toString());
    }

    private static String amount(String euro) {
        return "{\"amount\":\"" + euro + "\",\"currency\":\"EUR\"}";
    }
}
