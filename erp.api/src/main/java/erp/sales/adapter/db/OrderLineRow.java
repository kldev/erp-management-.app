package erp.sales.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.order_line_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "order_line_list")
@IdClass(OrderLineRow.Key.class)
class OrderLineRow {

    record Key(UUID orderId, int position) {}

    @Id UUID orderId;
    @Id int position;

    UUID productId;
    String sku;
    String productName;
    String vatCategory;
    int quantity;
    BigDecimal unitPrice;
    BigDecimal discount;
    BigDecimal net;

    protected OrderLineRow() {}
}
