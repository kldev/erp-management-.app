package erp.sales.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.order_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "order_list")
class OrderListRow {

    @Id UUID id;

    String number;
    UUID requestKey;
    UUID customerId;
    String customerName;
    String status;
    boolean pickup;
    String street;
    String postalCode;
    String city;
    String country;
    String currency;
    BigDecimal netTotal;
    Instant shippedAt;
    Instant deliveredAt;
    Instant cancelledAt;
    long version;
    Instant createdAt;
    UUID createdBy;
    String createdByName;
    UUID invoiceId;
    String invoiceNumber;
    String invoiceStatus;
    BigDecimal exchangeRate;
    String exchangeRateTable;
    LocalDate exchangeRateDate;

    protected OrderListRow() {}
}
