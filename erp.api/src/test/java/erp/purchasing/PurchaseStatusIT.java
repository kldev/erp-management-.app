package erp.purchasing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PurchaseStatusIT extends PurchasesSupport {

    private String olga;

    @BeforeEach
    void warehouseWorker() throws Exception {
        addAccount("olga@example.com", "warehouse");
        olga = signIn("olga@example.com");
    }

    @Test
    void aPurchaseGoesFromADraftToTheStock() throws Exception {
        ADMIN.sql("insert into app.stock_items values (?, 7)").param(lamp).update();
        var path = draft(line(lamp, 100, "80"), line(chair, 3, "380"));

        assertVersion(move(key, path, "submit", 1), 2);
        assertVersion(move(key, path, "approve", 2), 3);
        assertThat(stockOfProduct(lamp)).isEqualTo(7);
        assertVersion(move(olga, path, "receive", 3), 4);

        assertThat(stockOfProduct(lamp)).isEqualTo(107);
        assertThat(stockOfProduct(chair)).isEqualTo(3);
        var shown = shown(path);
        assertThat(shown.get("status").asString()).isEqualTo("received");
        for (var move : List.of("submittedAt", "approval", "receipt")) {
            assertThat(shown.get(move).isNull()).as(move).isFalse();
        }
        var movement = json(call(olga, "GET", "/api/stock/" + lamp + "/movements")).at("/items/0");
        assertThat(movement.get("type").asString()).isEqualTo("receipt");
        assertThat(movement.get("change").asInt()).isEqualTo(100);
        assertThat(movement.at("/document/type").asString()).isEqualTo("purchase_order");
        assertThat(movement.at("/document/id").asString()).isEqualTo(shown.get("id").asString());
        assertThat(movement.at("/document/number").asString()).isEqualTo(number(shown));
        // The cost in the catalog stays as it was.
        assertThat(ADMIN.sql("select distinct cost from app.products").query(String.class).single())
                .isEqualTo("80.00");
    }

    @Test
    void repeatedMovesChangeNothing() throws Exception {
        var path = draft(line(lamp, 200, "80"));
        addAccount("adam@example.com", "purchasing");
        assertVersion(move(key, path, "submit", 1), 2);
        assertVersion(move(key, path, "submit", 1), 2);
        assertVersion(move(signIn("adam@example.com"), path, "approve", 2), 3);
        // Also from the author, who could not approve it.
        assertVersion(move(key, path, "approve", 2), 3);
        assertVersion(move(olga, path, "receive", 3), 4);
        assertVersion(move(olga, path, "receive", 3), 4);
        assertThat(stockOfProduct(lamp)).isEqualTo(200);

        var cancelled = draft(line(lamp, 1, "80"));
        assertVersion(move(key, cancelled, "cancel", 1), 2);
        assertVersion(move(key, cancelled, "cancel", 1), 2);
    }

    /** Also an administrator, because the person counts and not the role. */
    @ParameterizedTest
    @CsvSource({"purchasing", "administrator"})
    void theAuthorDoesNotApproveALargePurchase(String role) throws Exception {
        addAccount("author@example.com", role);
        var author = signIn("author@example.com");
        var small =
                path(json(create(author, newKey(), purchase(line(lamp, 1, "9999.99")).toString())));
        var large =
                path(json(create(author, newKey(), purchase(line(lamp, 1, "10000")).toString())));
        move(author, small, "submit", 1);
        // Submitting it does not make anybody the author.
        move(key, large, "submit", 1);

        assertVersion(move(author, small, "approve", 2), 3);
        assertRefused(
                move(author, large, "approve", 2), 403, "purchase_order.author_cannot_approve");
        assertVersion(move(key, large, "approve", 2), 3);
    }

    @Test
    void whoeverRaisedTheAmountDoesNotApproveIt() throws Exception {
        addAccount("adam@example.com", "purchasing");
        var adam = signIn("adam@example.com");
        var path = draft(line(lamp, 100, "80"));
        change(adam, path, 1, purchase(line(lamp, 150, "80")));
        move(adam, path, "submit", 2);

        assertRefused(move(adam, path, "approve", 3), 403, "purchase_order.author_cannot_approve");
        assertVersion(move(key, path, "approve", 3), 4);
    }

    @Test
    void aDraftWithSomethingInactiveIsNotSubmitted() throws Exception {
        var path = draft(line(lamp, 1, "80"));
        ADMIN.sql("update app.products set active = false").update();
        assertRefused(move(key, path, "submit", 1), 409, "purchase_order.product_inactive");
        ADMIN.sql("update app.suppliers set active = false").update();
        assertRefused(move(key, path, "submit", 1), 409, "purchase_order.supplier_inactive");
    }

    /** The goods will come anyway. */
    @Test
    void aSubmittedPurchaseGoesOnWithoutAnActiveSupplierAndProduct() throws Exception {
        var path = draft(line(lamp, 5, "80"));
        move(key, path, "submit", 1);
        ADMIN.sql("update app.products set active = false").update();
        ADMIN.sql("update app.suppliers set active = false").update();

        assertVersion(move(key, path, "approve", 2), 3);
        assertVersion(move(olga, path, "receive", 3), 4);
        assertThat(stockOfProduct(lamp)).isEqualTo(5);
    }

    @ParameterizedTest
    @CsvSource({
        "'',                      approve, not_submitted",
        "'',                      receive, not_approved",
        "submit,                  receive, not_approved",
        "submit approve,          submit,  not_draft",
        "submit approve receive,  submit,  not_draft",
        "submit approve receive,  approve, not_submitted",
        "submit approve receive,  cancel,  already_received",
        "cancel,                  submit,  not_draft",
        "submit cancel,           approve, not_submitted",
        "submit approve cancel,   receive, not_approved",
    })
    void aMoveThatIsNotAllowedIsRefused(String before, String move, String code) throws Exception {
        var path = draft(line(lamp, 1, "80"));
        var version = 1;
        for (var done : before.isEmpty() ? new String[0] : before.split(" ")) {
            assertVersion(move(sessionFor(done), path, done, version), ++version);
        }

        assertRefused(move(sessionFor(move), path, move, version), 409, "purchase_order." + code);
        assertThat(stockOfProduct(lamp)).isEqualTo(before.contains("receive") ? 1 : 0);
    }

    @ParameterizedTest
    @CsvSource({
        "submit,  '',             warehouse",
        "cancel,  '',             warehouse",
        "approve, submit,         warehouse",
        "receive, submit approve, purchasing",
    })
    void everyMoveIsGuarded(String move, String before, String withoutPermission) throws Exception {
        var path = draft(line(lamp, 1, "80"));
        var version = 1;
        for (var done : before.isEmpty() ? new String[0] : before.split(" ")) {
            assertVersion(move(sessionFor(done), path, done, version), ++version);
        }

        assertRefused(move(sessionFor(move), path, move, 7), 409, "general.stale_version");
        assertInvalid(
                call(sessionFor(move), "POST", path + "/" + move, "{}"),
                "version general.required");
        assertRefused(
                move(sessionFor(move), PURCHASES + "/" + UUID.randomUUID(), move, 1),
                404,
                "general.not_found");
        for (var role : List.of(withoutPermission, "sales", "finance")) {
            addAccount("no-" + role + "@example.com", role);
            assertRefused(
                    move(signIn("no-" + role + "@example.com"), path, move, version),
                    403,
                    "general.not_allowed");
        }
        assertRefused(move(null, path, move, version), 401, "general.not_signed_in");
        assertThat(shown(path).get("version").asLong()).isEqualTo(version);
        assertThat(stockOfProduct(lamp)).isZero();
    }

    private String sessionFor(String move) {
        return move.equals("receive") ? olga : key;
    }
}
