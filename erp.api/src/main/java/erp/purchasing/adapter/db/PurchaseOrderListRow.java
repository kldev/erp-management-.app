package erp.purchasing.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.purchase_order_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "purchase_order_list")
class PurchaseOrderListRow {

    @Id UUID id;

    String number;
    UUID requestKey;
    String requestDigest;
    UUID supplierId;
    String supplierName;
    String status;
    UUID authorId;
    String authorName;
    String currency;
    BigDecimal netTotal;
    Instant submittedAt;
    String approvedByName;
    Instant approvedAt;
    String receivedByName;
    Instant receivedAt;
    Instant cancelledAt;
    long version;
    Instant createdAt;
    UUID createdBy;
    BigDecimal exchangeRate;
    String exchangeRateTable;
    LocalDate exchangeRateDate;

    protected PurchaseOrderListRow() {}
}
