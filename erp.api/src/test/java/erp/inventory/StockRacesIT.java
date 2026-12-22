package erp.inventory;

import static erp.catalog.CatalogRows.addCategory;
import static erp.catalog.CatalogRows.addProduct;
import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.ApiSupport;
import erp.testing.Concurrently;
import java.net.http.HttpResponse;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;

class StockRacesIT extends ApiSupport {

    private String olga;
    private UUID lamp;

    @BeforeEach
    void warehouseKeeperAndAProduct() throws Exception {
        addAccount("olga@example.com", "warehouse");
        olga = signIn("olga@example.com");
        lamp = addProduct("LMP-001", "Lampa", addCategory("Lampy"));
    }

    @RepeatedTest(5)
    void twentyPeopleTakeTheLastTenPieces() throws Exception {
        assertThat(adjust(10).call().statusCode()).isEqualTo(201);

        var responses = Concurrently.run(Collections.nCopies(20, adjust(-1)));

        assertThat(responses).filteredOn(response -> response.statusCode() == 201).hasSize(10);
        assertThat(responses)
                .filteredOn(response -> response.statusCode() != 201)
                .hasSize(10)
                .allSatisfy(response -> assertRefused(response, 409, "stock.not_enough"));
        assertThat(quantities()).containsExactly(0);
        assertHistoryAddsUp(11);
    }

    /** Nobody finds the row of the stock yet, and only one of them can add it. */
    @RepeatedTest(5)
    void theFirstMovementsOfAProductComeTogether() throws Exception {
        var responses = Concurrently.run(Collections.nCopies(10, adjust(5)));

        assertThat(responses).allSatisfy(r -> assertThat(r.statusCode()).isEqualTo(201));
        assertThat(quantities()).containsExactly(50);
        assertHistoryAddsUp(10);
    }

    private Callable<HttpResponse<String>> adjust(int change) {
        return () ->
                call(
                        olga,
                        "POST",
                        "/api/stock/" + lamp + "/adjustments",
                        "{\"change\":%d,\"reason\":\"Count\"}".formatted(change));
    }

    private void assertHistoryAddsUp(int size) {
        var movements = MovementHistory.of(lamp);
        assertThat(movements).hasSize(size);
        assertThat(MovementHistory.firstMismatch(movements)).isEmpty();
        assertThat(movements.getLast().quantityAfter()).isEqualTo(quantities().getFirst());
    }

    private static List<Integer> quantities() {
        return ADMIN.sql("select quantity from app.stock_items").query(Integer.class).list();
    }
}
