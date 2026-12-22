package erp.purchasing;

import static erp.tax.RateRows.removeRate;
import static erp.tax.RateRows.setRate;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;
import tools.jackson.databind.node.ObjectNode;

class PurchaseInEuroIT extends PurchasesSupport {

    private String adam;

    @BeforeEach
    void anotherBuyer() throws Exception {
        addAccount("adam@example.com", "purchasing");
        adam = signIn("adam@example.com");
    }

    @Test
    void aLargePurchaseInEuroIsApprovedBySomebodyElse() throws Exception {
        var published = setRate("4.3000");
        var path = path(json(create(inEuro(100, "30"))));
        var draft = shown(path);
        assertThat(draft.get("exchangeRate").isNull()).isTrue();
        assertThat(draft.get("netTotalInPln").isNull()).isTrue();
        assertThat(draft.get("needsAnotherApprover").asBoolean()).isTrue();

        assertVersion(move(key, path, "submit", 1), 2);

        var submitted = shown(path);
        assertThat(submitted.get("netTotal").toString())
                .isEqualTo("{\"amount\":\"3000.00\",\"currency\":\"EUR\"}");
        assertThat(submitted.get("netTotalInPln").toString())
                .isEqualTo("{\"amount\":\"12900.00\",\"currency\":\"PLN\"}");
        assertThat(submitted.get("exchangeRate").toString())
                .isEqualTo(
                        "{\"rate\":\"4.3000\",\"table\":\"246/A/NBP/2026\",\"date\":\"%s\"}"
                                .formatted(published));
        assertRefused(move(key, path, "approve", 2), 403, "purchase_order.author_cannot_approve");
        assertVersion(move(adam, path, "approve", 2), 3);
        addAccount("olga@example.com", "warehouse");
        assertVersion(move(signIn("olga@example.com"), path, "receive", 3), 4);
        assertThat(stockOfProduct(lamp)).isEqualTo(100);
    }

    /** Below 9999.99 PLN, then 10000.04. The later rate would turn both answers around. */
    @ParameterizedTest
    @CsvSource({"2325.58, 5.0000, false", "2325.59, 4.0000, true"})
    void aLaterRateDoesNotMoveTheLimit(String cost, String later, boolean another)
            throws Exception {
        setRate("4.3000");
        var path = path(json(create(inEuro(1, cost))));
        move(key, path, "submit", 1);
        setRate(later);

        assertThat(shown(path).get("needsAnotherApprover").asBoolean()).isEqualTo(another);
        assertThat(shown(path).at("/exchangeRate/rate").asString()).isEqualTo("4.3000");
        if (another) {
            assertRefused(
                    move(key, path, "approve", 2), 403, "purchase_order.author_cannot_approve");
        } else {
            assertVersion(move(key, path, "approve", 2), 3);
        }
    }

    @Test
    void withoutARateADraftIsMadeAndChangedButNotSubmitted() throws Exception {
        removeRate();
        var path = path(json(create(inEuro(1, "30"))));
        assertVersion(change(key, path, 1, inEuro(2, "30")), 2);

        assertRefused(move(key, path, "submit", 2), 409, "tax.exchange_rate_missing");

        var shown = shown(path);
        assertThat(shown.get("status").asString()).isEqualTo("draft");
        assertThat(shown.get("version").asLong()).isEqualTo(2);
        // Nobody knows, which is not the same as no.
        assertThat(shown.get("needsAnotherApprover").isNull()).isTrue();
        var preview = json(call(key, "POST", PURCHASES + "/preview", inEuro(1, "30").toString()));
        assertThat(preview.get("needsAnotherApprover").isNull()).isTrue();
        assertThat(preview.at("/netTotal/currency").asString()).isEqualTo("EUR");
        assertVersion(move(key, path, "cancel", 2), 3);
        var inPln = draft(line(lamp, 1, "30"));
        assertVersion(move(key, inPln, "submit", 1), 2);
        assertThat(shown(inPln).get("exchangeRate").isNull()).isTrue();
        assertThat(shown(inPln).get("netTotalInPln").isNull()).isTrue();
    }

    @Test
    void aRepeatedSubmissionKeepsTheFirstRate() throws Exception {
        setRate("4.3000");
        var path = path(json(create(inEuro(1, "30"))));
        assertVersion(move(key, path, "submit", 1), 2);
        removeRate();

        assertVersion(move(key, path, "submit", 1), 2);

        assertThat(shown(path).at("/exchangeRate/rate").asString()).isEqualTo("4.3000");
    }

    @Test
    void anotherCurrencyMakesAnotherAuthor() throws Exception {
        var path = draft(line(lamp, 1, "30"));

        assertVersion(change(adam, path, 1, inEuro(1, "30")), 2);

        assertThat(shown(path).at("/netTotal/currency").asString()).isEqualTo("EUR");
        assertThat(shown(path).at("/author/id").asString()).isNotEqualTo(jan.toString());
    }

    @Test
    void theSameKeyWithAnotherCurrencyIsRefused() throws Exception {
        var requestKey = newKey();
        create(key, requestKey, purchase(line(lamp, 1, "30")).toString());

        assertRefused(
                create(key, requestKey, inEuro(1, "30").toString()),
                409,
                "purchase_order.key_already_used");
    }

    @Test
    void aCostInAnotherCurrencyIsRefused() throws Exception {
        var mixed = purchase(line(lamp, 1, "30")).put("currency", "EUR");
        for (var response :
                List.of(
                        create(mixed),
                        call(key, "POST", PURCHASES + "/preview", mixed.toString()))) {
            assertInvalid(response, "lines[0].unitCost general.currency_not_supported");
        }
        assertInvalid(
                create(purchase(line(lamp, 1, "30")).put("currency", "USD")),
                "currency general.currency_not_supported");
    }

    @Test
    void theDatabaseKeepsTheRateOfASubmittedPurchase() throws Exception {
        setRate("4.3000");
        var path = path(json(create(inEuro(1, "30"))));
        assertThatThrownBy(() ->
                        ADMIN.sql("update app.purchase_orders set exchange_rate = 4.3").update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_purchase_order_exchange_rate");
        move(key, path, "submit", 1);

        assertThatThrownBy(() ->
                        ADMIN.sql("update app.purchase_orders set exchange_rate = 4.4").update())
                .hasMessageContaining("Only a draft of a purchase can change");
        assertThat(
                        ADMIN.sql(
                                        "select changes #>> '{exchange_rate,new}' from audit.change_log"
                                                + " where table_name = 'purchase_orders' and operation = 'update'")
                                .query(String.class)
                                .single())
                .isEqualTo("4.3000");
    }

    private ObjectNode inEuro(int quantity, String cost) {
        return purchase(euroLine(lamp, quantity, cost)).put("currency", "EUR");
    }

    private static ObjectNode euroLine(UUID product, int quantity, String cost) {
        var line = line(product, quantity, cost);
        ((ObjectNode) line.get("unitCost")).put("currency", "EUR");
        return line;
    }
}
