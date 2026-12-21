package erp.inventory.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.product_stock, which has every product. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "product_stock")
class ProductStockRow {

    @Id UUID productId;
    int quantity;

    protected ProductStockRow() {}
}
