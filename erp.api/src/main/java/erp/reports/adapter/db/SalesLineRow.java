package erp.reports.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.sales_line_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "sales_line_list")
@IdClass(SalesLineRow.Key.class)
class SalesLineRow {

    record Key(UUID invoiceId, int position) {}

    @Id UUID invoiceId;
    @Id int position;

    LocalDate issueDate;
    UUID customerId;
    String customerName;
    String sku;
    String name;
    int quantity;
    BigDecimal net;
    BigDecimal vat;

    protected SalesLineRow() {}
}
