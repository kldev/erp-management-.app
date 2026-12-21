package erp.seed;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Opening stock of the sample goods: plenty, little and, for the goods that are not here, nothing.
 */
class StockSeed implements SeedStep {

    private static final String REASON = "Opening stock";

    static final List<Item> ITEMS =
            List.of(
                    item(2, "LMP-002", 18),
                    item(3, "LMP-003", 32),
                    item(4, "LMP-004", 7),
                    item(5, "KRZ-001", 24),
                    item(6, "KRZ-002", 2),
                    item(7, "KRZ-003", 140),
                    item(9, "BIU-001", 1250),
                    item(10, "BIU-002", 3400),
                    item(11, "BIU-003", 45),
                    item(12, "BIU-004", 38),
                    item(13, "KSI-001", 26),
                    item(14, "KSI-002", 4),
                    item(16, "KSI-004", 9),
                    item(17, "BEZ-001", 31),
                    // Exactly at its threshold, so it is low too.
                    item(18, "BEZ-002", 12),
                    item(19, "BEZ-003", 11),
                    item(20, "BEZ-004", 240),
                    item(21, "DYW-001", 3),
                    item(22, "DYW-002", 6),
                    item(23, "DYW-003", 52));

    record Item(UUID movementId, UUID productId, String sku, int pieces) {}

    @Override
    public String name() {
        return "Stock";
    }

    @Override
    public Summary run(Database database) throws SQLException {
        var added = new ArrayList<String>();
        var existing = new ArrayList<String>();
        for (var item : ITEMS) {
            // Goods that somebody else has added under the same SKU are not ours to count.
            if (!database.exists("select from app.product_list where id = ?", item.productId())) {
                continue;
            }
            // Any movement, also when the stock is back at zero.
            if (database.exists(
                    "select from app.stock_movement_list where product_id = ?", item.productId())) {
                existing.add(item.sku());
                continue;
            }
            database.write(procedures -> {
                procedures.actAs(Database.SYSTEM);
                procedures.call(
                        "call app.stock_adjust(?, ?, ?, ?)",
                        item.movementId(),
                        item.productId(),
                        item.pieces(),
                        REASON);
            });
            added.add(item.sku() + " " + item.pieces());
        }
        return new Summary(added, existing);
    }

    private static Item item(int number, String sku, int pieces) {
        return new Item(CatalogSeed.id(400 + number), CatalogSeed.id(300 + number), sku, pieces);
    }
}
