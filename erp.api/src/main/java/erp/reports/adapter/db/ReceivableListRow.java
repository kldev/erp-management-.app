package erp.reports.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.receivable_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "receivable_list")
class ReceivableListRow {

    @Id UUID invoiceId;

    UUID customerId;
    String customerName;
    LocalDate dueDate;
    BigDecimal gross;

    protected ReceivableListRow() {}
}
