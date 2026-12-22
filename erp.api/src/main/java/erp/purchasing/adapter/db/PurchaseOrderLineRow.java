package erp.purchasing.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.purchase_order_line_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "purchase_order_line_list")
@IdClass(PurchaseOrderLineRow.Key.class)
class PurchaseOrderLineRow {

    record Key(UUID purchaseOrderId, int position) {}

    @Id UUID purchaseOrderId;
    @Id int position;

    UUID productId;
    String sku;
    String productName;
    String vatCategory;
    int quantity;
    BigDecimal unitCost;
    BigDecimal net;
    boolean productActive;

    protected PurchaseOrderLineRow() {}
}
