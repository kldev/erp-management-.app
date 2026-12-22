package erp.reports.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** What the dashboard needs from a row of the view app.order_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "order_list")
class CountedOrderRow {

    @Id UUID id;

    String status;
    UUID invoiceId;

    protected CountedOrderRow() {}
}
