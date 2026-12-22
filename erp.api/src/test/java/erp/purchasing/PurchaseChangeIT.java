package erp.purchasing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PurchaseChangeIT extends PurchasesSupport {

    @Test
    void whoeverChangesTheContentBecomesTheAuthor() throws Exception {
        var adam = addAccount("adam@example.com", "purchasing");
        var furniture = SupplierRows.addSupplier("Meble Podhale", "0001000114");
        var path = draft(line(lamp, 100, "80"));

        var response =
                change(
                        signIn("adam@example.com"),
                        path,
                        1,
                        purchase(line(chair, 2, "380"), line(lamp, 1, "79.99"))
                                .put("supplierId", furniture.toString()));

        assertVersion(response, 2);
        var shown = shown(path);
        assertThat(shown.get("supplierName").asString()).isEqualTo("Meble Podhale");
        assertThat(shown.at("/author/id").asString()).isEqualTo(adam.toString());
        assertThat(shown.at("/netTotal/amount").asString()).isEqualTo("839.99");
        assertThat(shown.get("lines").valueStream().map(line -> line.get("sku").asString()))
                .containsExactly("KRZ-001", "LMP-001");
    }

    @Test
    void theSameContentChangesNothingNotEvenTheAuthor() throws Exception {
        addAccount("adam@example.com", "purchasing");
        var path = draft(line(lamp, 100, "80"));
        ADMIN.sql("update app.suppliers set active = false").update();

        assertVersion(
                change(signIn("adam@example.com"), path, 1, purchase(line(lamp, 100, "80.00"))), 1);

        assertThat(shown(path).at("/author/id").asString()).isEqualTo(jan.toString());
    }

    @Test
    void aChangeNeedsAnActiveSupplierAndProducts() throws Exception {
        var path = draft(line(lamp, 1, "80"));
        ADMIN.sql("update app.products set active = false where id = ?").param(chair).update();
        assertRefused(
                change(key, path, 1, purchase(line(chair, 1, "380"))),
                409,
                "purchase_order.product_inactive");

        ADMIN.sql("update app.suppliers set active = false").update();
        assertRefused(
                change(key, path, 1, purchase(line(lamp, 2, "80"))),
                409,
                "purchase_order.supplier_inactive");
        assertThat(shown(path).get("version").asLong()).isEqualTo(1);
    }

    @Test
    void aDeletedDraftIsGoneAndItsKeyIsFree() throws Exception {
        var requestKey = newKey();
        var body = purchase(line(lamp, 1, "80")).toString();
        var path = path(json(create(key, requestKey, body)));

        var deleted = call(key, "DELETE", path + "?version=1");

        assertThat(deleted.statusCode()).isEqualTo(204);
        assertThat(deleted.body()).isEmpty();
        assertRefused(call(key, "DELETE", path + "?version=1"), 404, "general.not_found");
        assertRefused(call(key, "GET", path), 404, "general.not_found");
        assertThat(path(json(create(key, requestKey, body)))).isNotEqualTo(path);
    }

    @Test
    void aSubmittedPurchaseNeitherChangesNorDisappears() throws Exception {
        var path = draft(line(lamp, 1, "80"));
        move(key, path, "submit", 1);

        // Also the same content.
        assertRefused(
                change(key, path, 2, purchase(line(lamp, 1, "80"))),
                409,
                "purchase_order.not_draft");
        assertRefused(call(key, "DELETE", path + "?version=2"), 409, "purchase_order.not_draft");
    }

    @Test
    void everyChangeNeedsTheCurrentVersion() throws Exception {
        var path = draft(line(lamp, 1, "80"));

        assertRefused(
                change(key, path, 7, purchase(line(lamp, 2, "80"))), 409, "general.stale_version");
        assertRefused(call(key, "DELETE", path + "?version=7"), 409, "general.stale_version");
        assertInvalid(call(key, "DELETE", path), "version general.required");
        assertThat(shown(path).get("version").asLong()).isEqualTo(1);
    }

    @Test
    void reportsAllErrorsAtOnce() throws Exception {
        var path = draft(line(lamp, 1, "80"));
        assertInvalid(
                call(key, "PUT", path, "{}"),
                "version general.required",
                "supplierId general.required",
                "currency general.required",
                "lines purchase_order.no_lines");
        var unknown = UUID.randomUUID();
        assertInvalid(
                change(
                        key,
                        path,
                        1,
                        purchase(line(unknown, 1, "-1")).put("supplierId", unknown.toString())),
                "supplierId general.unknown_reference",
                "lines[0].productId general.unknown_reference",
                "lines[0].unitCost general.out_of_range");
    }

    @Test
    void anUnknownPurchaseIsNotFound() throws Exception {
        var unknown = PURCHASES + "/" + UUID.randomUUID();
        assertRefused(
                change(key, unknown, 1, purchase(line(lamp, 1, "80"))), 404, "general.not_found");
        assertRefused(call(key, "DELETE", unknown + "?version=1"), 404, "general.not_found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"warehouse", "sales", "finance"})
    void onlyABuyerMayChange(String role) throws Exception {
        var path = draft(line(lamp, 1, "80"));
        addAccount("other@example.com", role);
        var session = signIn("other@example.com");

        assertRefused(call(session, "PUT", path, "{}"), 403, "general.not_allowed");
        assertRefused(call(session, "DELETE", path + "?version=1"), 403, "general.not_allowed");
        assertRefused(call(null, "PUT", path, "{}"), 401, "general.not_signed_in");
        assertRefused(call(null, "DELETE", path + "?version=1"), 401, "general.not_signed_in");
        assertThat(shown(path).get("version").asLong()).isEqualTo(1);
    }
}
