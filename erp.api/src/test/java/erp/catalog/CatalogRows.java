package erp.catalog;

import erp.testing.DatabaseSupport;
import java.util.UUID;

/** Categories and products written straight to the tables, for tests about something else. */
public final class CatalogRows {

    /** The only account that is there after cleaning. */
    public static final UUID SYSTEM = UUID.fromString("00000000-0000-7000-8000-000000000001");

    private CatalogRows() {}

    public static UUID addCategory(String name) {
        var id = UUID.randomUUID();
        DatabaseSupport.ADMIN
                .sql("insert into app.categories (id, name, created_by) values (?, ?, ?)")
                .params(id, name, SYSTEM)
                .update();
        return id;
    }

    /** With a low stock threshold of 20. */
    public static UUID addProduct(String sku, String name, UUID category) {
        var id = UUID.randomUUID();
        DatabaseSupport.ADMIN
                .sql(
                        """
                        insert into app.products (id, sku, name, description, category_id,
                            price, price_currency, cost, cost_currency, vat_category,
                            low_stock_threshold, created_by)
                        values (?, ?, ?, '', ?, 129.99, 'PLN', 80, 'PLN', 'standard', 20, ?)
                        """)
                .params(id, sku, name, category, SYSTEM)
                .update();
        return id;
    }
}
