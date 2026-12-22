package erp.purchasing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PurchaseCreateIT extends PurchasesSupport {

    @Test
    void createsADraftOfItsAuthor() throws Exception {
        var response = create(purchase(line(lamp, 100, "80"), line(chair, 3, "0.05")));

        assertThat(response.statusCode()).isEqualTo(201);
        var created = json(response);
        assertThat(created.propertyNames()).containsExactly("id", "number");
        assertThat(number(created)).matches("PO-[0-9]{4}-00001");
        assertThat(response.headers().firstValue("Location")).contains(path(created));
        assertThat(
                        ADMIN.sql(
                                        "select concat_ws('|', status, supplier_id, author_id, created_by,"
                                                + " currency, net_total, version) from app.purchase_orders")
                                .query(String.class)
                                .single())
                .isEqualTo("draft|%s|%s|%s|PLN|8000.15|1".formatted(supplier, jan, jan));
        // A draft moves no goods.
        assertThat(
                        ADMIN.sql("select count(*) from app.stock_movements")
                                .query(Integer.class)
                                .single())
                .isZero();
    }

    @Test
    void reportsAllErrorsAtOnce() throws Exception {
        assertInvalid(
                call(key, "POST", PURCHASES, "{}"),
                "Idempotency-Key general.required",
                "supplierId general.required",
                "currency general.required",
                "lines purchase_order.no_lines");

        var unknown = UUID.randomUUID();
        var withoutCost = line(null, null, null);
        withoutCost.putNull("unitCost");
        assertInvalid(
                create(
                        purchase(
                                        line(lamp, 0, "-1"),
                                        line(unknown, 1, "abc"),
                                        line(lamp, 1, "1"),
                                        withoutCost)
                                .put("supplierId", unknown.toString())),
                "supplierId general.unknown_reference",
                "lines[0].quantity general.out_of_range",
                "lines[0].unitCost general.out_of_range",
                "lines[1].productId general.unknown_reference",
                "lines[1].unitCost general.invalid_format",
                "lines[2].productId purchase_order.duplicate_product",
                "lines[3].productId general.required",
                "lines[3].quantity general.required",
                "lines[3].unitCost general.required");
        assertInvalid(
                create(key, "not-a-key", purchase(line(lamp, 1, "80")).toString()),
                "Idempotency-Key general.invalid_format");
        assertThat(countPurchases()).isZero();
    }

    @Test
    void anInactiveSupplierOrProductIsRefused() throws Exception {
        ADMIN.sql("update app.products set active = false where id = ?").param(chair).update();
        assertRefused(
                create(purchase(line(lamp, 1, "80"), line(chair, 1, "380"))),
                409,
                "purchase_order.product_inactive");

        ADMIN.sql("update app.suppliers set active = false").update();
        assertRefused(
                create(purchase(line(lamp, 1, "80"))), 409, "purchase_order.supplier_inactive");
        assertThat(countPurchases()).isZero();
    }

    /** Whatever has happened to the draft, its supplier and its products since then. */
    @Test
    void aRepeatedRequestGivesTheSameAnswer() throws Exception {
        var requestKey = newKey();
        var first = create(key, requestKey, purchase(line(lamp, 100, "80")).toString());
        ADMIN.sql("update app.purchase_order_lines set quantity = 1, net = 80").update();
        ADMIN.sql(
                        "update app.purchase_orders set net_total = 80, status = 'submitted',"
                                + " submitted_at = now(), version = 3")
                .update();
        ADMIN.sql("update app.suppliers set active = false").update();
        ADMIN.sql("update app.products set active = false").update();

        // The same amount, typed in another way.
        var repeated = create(key, requestKey, purchase(line(lamp, 100, "80.00")).toString());

        assertThat(repeated.statusCode()).isEqualTo(201);
        assertThat(repeated.body()).isEqualTo(first.body());
        // What the purchase contains now is not what the key was used for.
        assertRefused(
                create(key, requestKey, purchase(line(lamp, 1, "80")).toString()),
                409,
                "purchase_order.key_already_used");
        assertThat(countPurchases()).isEqualTo(1);
    }

    @Test
    void aRefusedRequestDoesNotUseUpItsKey() throws Exception {
        var requestKey = newKey();
        ADMIN.sql("update app.suppliers set active = false").update();
        create(key, requestKey, purchase(line(lamp, 1, "80")).toString());
        ADMIN.sql("update app.suppliers set active = true").update();

        assertThat(create(key, requestKey, purchase(line(lamp, 2, "80")).toString()).statusCode())
                .isEqualTo(201);
    }

    @Test
    void theSameKeyOfAnotherPersonIsAnotherPurchase() throws Exception {
        addAccount("adam@example.com", "purchasing");
        var requestKey = newKey();
        var body = purchase(line(lamp, 1, "80")).toString();

        var ofJan = json(create(key, requestKey, body));
        var ofAdam = json(create(signIn("adam@example.com"), requestKey, body));

        assertThat(ofAdam.get("id")).isNotEqualTo(ofJan.get("id"));
        assertThat(countPurchases()).isEqualTo(2);
    }

    @Test
    void aPreviewCountsAndSavesNothing() throws Exception {
        ADMIN.sql("update app.products set active = false where id = ?").param(chair).update();

        var response =
                call(
                        key,
                        "POST",
                        PURCHASES + "/preview",
                        lines(line(lamp, 100, "80"), line(chair, 1, "1999.99")).toString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body())
                .isEqualTo(
                        """
                        {"lines":[\
                        {"productId":"%s","net":{"amount":"8000.00","currency":"PLN"},"active":true},\
                        {"productId":"%s","net":{"amount":"1999.99","currency":"PLN"},"active":false}],\
                        "netTotal":{"amount":"9999.99","currency":"PLN"},"needsAnotherApprover":false}\
                        """
                                .formatted(lamp, chair));
        var large = lines(line(lamp, 100, "80"), line(chair, 1, "2000")).toString();
        assertThat(
                        json(call(key, "POST", PURCHASES + "/preview", large))
                                .get("needsAnotherApprover")
                                .asBoolean())
                .isTrue();
        assertThat(countPurchases()).isZero();
    }

    @Test
    void aPreviewReportsWrongLines() throws Exception {
        assertInvalid(
                call(key, "POST", PURCHASES + "/preview", "{}"),
                "currency general.required",
                "lines purchase_order.no_lines");
        assertInvalid(
                call(
                        key,
                        "POST",
                        PURCHASES + "/preview",
                        lines(line(UUID.randomUUID(), 0, "80")).toString()),
                "lines[0].productId general.unknown_reference",
                "lines[0].quantity general.out_of_range");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "/preview"})
    void onlyABuyerMayBuy(String operation) throws Exception {
        var body = purchase(line(lamp, 1, "80")).toString();
        for (var role : new String[] {"warehouse", "sales", "finance"}) {
            addAccount(role + "@example.com", role);
            assertRefused(
                    call(signIn(role + "@example.com"), "POST", PURCHASES + operation, body),
                    403,
                    "general.not_allowed");
        }
        assertRefused(
                call(null, "POST", PURCHASES + operation, body), 401, "general.not_signed_in");
    }
}
