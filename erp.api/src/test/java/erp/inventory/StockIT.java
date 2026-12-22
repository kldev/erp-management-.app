package erp.inventory;

import static erp.catalog.CatalogRows.addCategory;
import static erp.catalog.CatalogRows.addProduct;
import static org.assertj.core.api.Assertions.assertThat;

import erp.inventory.MovementHistory.Movement;
import erp.testing.ApiSupport;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StockIT extends ApiSupport {

    private UUID olga;
    private String key;
    private UUID lamp;

    @BeforeEach
    void warehouseKeeperAndAProduct() throws Exception {
        olga = addAccount("olga@example.com", "warehouse");
        key = signIn("olga@example.com");
        lamp = addProduct("LMP-001", "Lampa", addCategory("Lampy"));
    }

    @Test
    void adjustsTheStockInTheNameOfThePerson() throws Exception {
        var response = adjust(key, lamp, "100", " Opening stock ");

        assertThat(response.statusCode()).isEqualTo(201);
        var id = UUID.fromString(json(response).get("id").asString());
        assertThat(
                        ADMIN.sql(
                                        "select created_by from app.stock_movements"
                                                + " where id = ? and reason = 'Opening stock'")
                                .param(id)
                                .query(UUID.class)
                                .single())
                .isEqualTo(olga);

        assertThat(adjust(key, lamp, "-30", "Broken").statusCode()).isEqualTo(201);
        assertThat(MovementHistory.of(lamp))
                .containsExactly(new Movement(100, 100), new Movement(-30, 70));
        assertThat(ADMIN.sql("select version from app.products").query(Long.class).single())
                .isEqualTo(1);
    }

    /** A difference has no target state, so the second one cannot be recognised. */
    @Test
    void theSameRequestSentTwiceChangesTheStockTwice() throws Exception {
        adjust(key, lamp, "5", "Found");
        assertThat(adjust(key, lamp, "5", "Found").statusCode()).isEqualTo(201);

        assertThat(MovementHistory.of(lamp))
                .containsExactly(new Movement(5, 5), new Movement(5, 10));
    }

    @Test
    void moreThanThereIsCannotBeTaken() throws Exception {
        assertRefused(adjust(key, lamp, "-1", "Lost"), 409, "stock.not_enough");
        adjust(key, lamp, "5", "Found");
        assertRefused(adjust(key, lamp, "-6", "Lost"), 409, "stock.not_enough");
        assertThat(adjust(key, lamp, "-5", "Lost").statusCode()).isEqualTo(201);

        assertThat(MovementHistory.of(lamp)).hasSize(2);
    }

    @Test
    void anInactiveProductStillLiesOnTheShelf() throws Exception {
        ADMIN.sql("update app.products set active = false").update();

        assertThat(adjust(key, lamp, "5", "Found").statusCode()).isEqualTo(201);
    }

    @Test
    void wrongDataIsRefused() throws Exception {
        assertInvalid(
                call(key, "POST", path(lamp), "{}"),
                "change general.required",
                "reason stock.reason_required");
        assertInvalid(
                adjust(key, lamp, "0", "a".repeat(201)),
                "change general.out_of_range",
                "reason general.too_long");
        assertInvalid(adjust(key, lamp, "1000001", "Found"), "change general.out_of_range");
        // Not cut to 2 without a word.
        assertInvalid(adjust(key, lamp, "2.5", "Found"), "change general.invalid_format");
        // Too big for the parser, which does not say where it stopped.
        assertRefused(adjust(key, lamp, "99999999999", "Found"), 400, "general.invalid_data");
        assertThat(MovementHistory.of(lamp)).isEmpty();
    }

    @Test
    void listsMovementsFromTheNewestInParts() throws Exception {
        addAccount("piotr@example.com", "sales");
        var piotr = signIn("piotr@example.com");
        var other = addProduct("LMP-002", "Żarówka", addCategory("Żarówki"));
        adjust(key, other, "7", "Found");
        adjust(key, lamp, "100", "Opening stock");
        adjust(key, lamp, "-30", "Broken");
        adjust(key, lamp, "1", "Found");

        var first = call(piotr, "GET", movements(lamp) + "?size=2");
        assertThat(first.statusCode()).isEqualTo(200);
        assertThat(json(first).get("hasMore").asBoolean()).isTrue();
        assertThat(json(first).get("items")).hasSize(2);
        var broken = json(first).get("items").get(1);
        assertThat(broken.get("type").asString()).isEqualTo("adjustment");
        assertThat(broken.get("change").asInt()).isEqualTo(-30);
        assertThat(broken.get("quantityAfter").asInt()).isEqualTo(70);
        assertThat(broken.get("reason").asString()).isEqualTo("Broken");
        assertThat(broken.get("createdByName").asString()).isEqualTo("olga");
        assertThat(broken.get("document").isNull()).isTrue();
        assertThat(Instant.parse(broken.get("createdAt").asString()))
                .isBetween(Instant.now().minusSeconds(60), Instant.now().plusSeconds(60));

        var second = json(call(piotr, "GET", movements(lamp) + "?size=2&page=1"));
        assertThat(second.get("hasMore").asBoolean()).isFalse();
        assertThat(second.get("items")).hasSize(1);
        assertThat(second.get("items").get(0).get("reason").asString()).isEqualTo("Opening stock");
    }

    @Test
    void aProductWithoutMovementsHasAnEmptyList() throws Exception {
        assertThat(call(key, "GET", movements(lamp)).body())
                .isEqualTo("{\"items\":[],\"hasMore\":false}");
    }

    @Test
    void movementsAreForPeopleWithTheCatalog() throws Exception {
        addAccount("ewa@example.com", "finance");

        assertRefused(
                call(signIn("ewa@example.com"), "GET", movements(lamp)),
                403,
                "general.not_allowed");
        assertRefused(call(null, "GET", movements(lamp)), 401, "general.not_signed_in");
        assertInvalid(
                call(key, "GET", movements(lamp) + "?page=-1&size=101"),
                "page general.out_of_range",
                "size general.out_of_range");
    }

    @Test
    void anUnknownProductIsNotFound() throws Exception {
        assertRefused(call(key, "GET", movements(UUID.randomUUID())), 404, "general.not_found");
        assertRefused(adjust(key, UUID.randomUUID(), "1", "Found"), 404, "general.not_found");
    }

    @Test
    void salesCannotAdjust() throws Exception {
        addAccount("piotr@example.com", "sales");

        assertRefused(
                adjust(signIn("piotr@example.com"), lamp, "1", "Found"),
                403,
                "general.not_allowed");
        assertRefused(adjust(null, lamp, "1", "Found"), 401, "general.not_signed_in");
    }

    /** The change is a text, so a test may also send a wrong number. */
    private HttpResponse<String> adjust(String key, UUID product, String change, String reason)
            throws Exception {
        return call(
                key,
                "POST",
                path(product),
                "{\"change\":%s,\"reason\":\"%s\"}".formatted(change, reason));
    }

    private static String movements(UUID product) {
        return "/api/stock/" + product + "/movements";
    }

    private static String path(UUID product) {
        return "/api/stock/" + product + "/adjustments";
    }
}
