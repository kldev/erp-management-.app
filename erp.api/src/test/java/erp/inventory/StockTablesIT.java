package erp.inventory;

import static erp.catalog.CatalogRows.SYSTEM;
import static erp.catalog.CatalogRows.addCategory;
import static erp.catalog.CatalogRows.addProduct;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.testing.DatabaseSupport;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** What the stock expects from the database itself, without the application in between. */
class StockTablesIT extends DatabaseSupport {

    private static final String AS_SYSTEM = URL + "?options=-c%20erp.actor_id=" + SYSTEM;
    private static final String ADJUST = "call app.stock_adjust(gen_random_uuid(), ?, ?, ?)";

    /** The same user as in the application. */
    private static final JdbcClient APP =
            JdbcClient.create(new DriverManagerDataSource(AS_SYSTEM, "erp_app", "test"));

    private static final JdbcClient READER =
            JdbcClient.create(new DriverManagerDataSource(URL, "erp_reader", "test"));

    record Movement(int change, int quantityAfter, String reason, String createdByName) {}

    private UUID lamp;

    @BeforeEach
    void product() {
        lamp = addProduct("LMP-001", "Lampa", addCategory("Lampy"));
    }

    @Test
    void anAdjustmentChangesTheStockAndLeavesAMovement() {
        assertThat(quantity()).isZero();

        adjust(100, "Opening stock");
        adjust(-30, "Broken in transport");

        assertThat(quantity()).isEqualTo(70);
        assertThat(movements())
                .containsExactly(
                        new Movement(100, 100, "Opening stock", "System"),
                        new Movement(-30, 70, "Broken in transport", "System"));
    }

    @Test
    void theStockNeverGoesBelowZero() {
        assertThatThrownBy(() -> adjust(-1, "Lost"))
                .hasRootCauseInstanceOf(SQLException.class)
                .rootCause()
                .extracting(e -> ((SQLException) e).getSQLState())
                .isEqualTo("ER003");
        assertThat(ADMIN.sql("select count(*) from app.stock_items").query(Integer.class).single())
                .isZero();

        adjust(5, "Found");
        adjust(-5, "Lost");
        assertThatThrownBy(() -> adjust(-1, "Lost")).hasMessageContaining("Not enough stock");
        assertThat(quantity()).isZero();
        assertThat(movements()).hasSize(2);
    }

    /** The one that has waited longer has the earlier start and still comes second. */
    @Test
    void movementsKeepTheOrderOfTheChangesAndNotOfTheTransactions() throws SQLException {
        try (var early = DriverManager.getConnection(AS_SYSTEM, "erp_app", "test")) {
            early.setAutoCommit(false);
            early.createStatement().execute("select now()");
            adjust(10, "Second to start");
            try (var call = early.prepareCall(ADJUST)) {
                call.setObject(1, lamp);
                call.setInt(2, 1);
                call.setString(3, "First to start");
                call.execute();
            }
            early.commit();
        }

        assertThat(movements()).extracting(Movement::quantityAfter).containsExactly(10, 11);
        assertThat(
                        READER.sql("select reason from app.stock_movement_list order by created_at")
                                .query(String.class)
                                .list())
                .containsExactly("Second to start", "First to start");
    }

    @ParameterizedTest
    @CsvSource({"20, 19, true", "20, 20, true", "20, 21, false", "0, 0, false", "1, 0, true"})
    void theStockIsLowAtTheThreshold(int threshold, int quantity, boolean low) {
        ADMIN.sql("update app.products set low_stock_threshold = ?").param(threshold).update();
        if (quantity > 0) {
            adjust(quantity, "Opening stock");
        }

        assertThat(
                        READER.sql("select low from app.product_stock where product_id = ?")
                                .param(lamp)
                                .query(Boolean.class)
                                .single())
                .isEqualTo(low);
    }

    @Test
    void theStockStopsBeingLowAndIsLowAgain() {
        assertThat(lowStock()).containsExactly(lamp);

        adjust(100, "Opening stock");
        assertThat(lowStock()).isEmpty();

        ADMIN.sql("update app.products set low_stock_threshold = 100").update();
        assertThat(lowStock()).containsExactly(lamp);

        ADMIN.sql("update app.products set low_stock_threshold = 0").update();
        assertThat(lowStock()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "update app.stock_movements set reason = 'Other'",
                "delete from app.stock_movements"
            })
    void aMovementNeverChanges(String change) {
        adjust(100, "Opening stock");

        assertThatThrownBy(() -> ADMIN.sql(change).update())
                .hasMessageContaining("A stock movement never changes");
        assertThat(movements()).extracting(Movement::reason).containsExactly("Opening stock");
    }

    /** Type, change, stock after, reason and the number of a document. */
    @ParameterizedTest
    @ValueSource(
            strings = {
                "'gift', 1, 1, 'Found', null",
                "'adjustment', 0, 1, 'Found', null",
                "'adjustment', 1, -1, 'Found', null",
                "'adjustment', 1, 1, null, null",
                "'adjustment', 1, 1, 'Found', 'SO-2026-00001'",
                "'receipt', -1, 1, null, 'PO-2026-00001'",
                "'return', -1, 1, null, 'SO-2026-00001'",
                "'issue', 1, 1, null, 'SO-2026-00001'",
                "'issue', -1, 1, null, null",
                "'issue', -1, 1, 'Sold', 'SO-2026-00001'",
            })
    void wrongMovementsAreStopped(String values) {
        assertThatThrownBy(() -> addMovement(values))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("violates check constraint");
    }

    @Test
    void aDocumentMovesAProductOnlyOnceInEachDirection() {
        addMovement("'issue', -1, 1, null, 'SO-2026-00001'");
        addMovement("'return', 1, 2, null, 'SO-2026-00001'");

        assertThatThrownBy(() -> addMovement("'return', 1, 3, null, 'SO-2026-00001'"))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("ux_stock_movement_document");
    }

    private void adjust(int change, String reason) {
        APP.sql(ADJUST).params(lamp, change, reason).update();
    }

    /** With a number the movement also gets the identifier and the type of an order. */
    private void addMovement(String values) {
        ADMIN.sql(
                        """
                        insert into app.stock_movements (id, product_id, type, change, quantity_after,
                            reason, document_number, document_type, document_id, created_by)
                        select gen_random_uuid(), ?, type, change, quantity_after, reason, number,
                            case when number is not null then 'order' end,
                            case when number is not null then ?::uuid end, ?
                        from (values (%s)) v (type, change, quantity_after, reason, number)
                        """
                                .formatted(values))
                .params(lamp, EWA, SYSTEM)
                .update();
    }

    private int quantity() {
        return READER.sql("select quantity from app.product_stock where product_id = ?")
                .param(lamp)
                .query(Integer.class)
                .single();
    }

    private static List<Movement> movements() {
        return READER.sql(
                        "select change, quantity_after, reason, created_by_name"
                                + " from app.stock_movement_list order by position")
                .query(Movement.class)
                .list();
    }

    private static List<UUID> lowStock() {
        return READER.sql("select product_id from app.product_stock where low")
                .query(UUID.class)
                .list();
    }
}
