package erp.catalog.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.product_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "product_list")
class ProductListRow {

    @Id UUID id;

    String sku;
    String name;
    String description;
    UUID categoryId;
    String categoryName;
    boolean categoryActive;
    BigDecimal price;
    String priceCurrency;
    BigDecimal cost;
    String costCurrency;
    String vatCategory;
    int lowStockThreshold;
    boolean active;
    long version;
    int stock;
    boolean lowStock;

    protected ProductListRow() {}
}
