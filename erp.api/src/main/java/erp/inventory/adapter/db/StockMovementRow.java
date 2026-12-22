package erp.inventory.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.stock_movement_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "stock_movement_list")
class StockMovementRow {

    @Id UUID id;

    long position;
    UUID productId;
    String type;
    int change;
    int quantityAfter;
    String reason;
    Instant createdAt;
    String createdByName;
    String documentType;
    UUID documentId;
    String documentNumber;

    protected StockMovementRow() {}
}
