package erp.invoicing.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.invoice_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "invoice_list")
class InvoiceListRow {

    @Id UUID id;

    String number;
    UUID orderId;
    String orderNumber;
    UUID customerId;
    String status;
    String buyerKind;
    String buyerName;
    String buyerTaxCountry;
    String buyerTaxNumber;
    String buyerStreet;
    String buyerPostalCode;
    String buyerCity;
    String buyerCountry;
    String deliveryCountry;
    String currency;
    LocalDate issueDate;
    LocalDate dueDate;
    boolean overdue;
    BigDecimal grossTotal;
    Instant paidAt;
    Instant cancelledAt;
    long version;
    Instant createdAt;
    String createdByName;
    BigDecimal exchangeRate;
    String exchangeRateTable;
    LocalDate exchangeRateDate;
    boolean evidenceMissing;

    protected InvoiceListRow() {}
}
