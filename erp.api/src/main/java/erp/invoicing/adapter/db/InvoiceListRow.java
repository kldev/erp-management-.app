package erp.invoicing.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.invoice_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "invoice_list")
class InvoiceListRow {

    @Id UUID id;

    UUID orderId;
    String status;

    protected InvoiceListRow() {}
}
