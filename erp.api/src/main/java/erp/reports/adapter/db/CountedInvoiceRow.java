package erp.reports.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** What the dashboard needs from a row of the view app.invoice_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "invoice_list")
class CountedInvoiceRow {

    @Id UUID id;

    String status;
    boolean overdue;
    boolean evidenceMissing;

    protected CountedInvoiceRow() {}
}
