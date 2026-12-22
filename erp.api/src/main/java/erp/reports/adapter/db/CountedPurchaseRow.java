package erp.reports.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** What the dashboard needs from a row of the view app.purchase_order_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "purchase_order_list")
class CountedPurchaseRow {

    @Id UUID id;

    String status;

    protected CountedPurchaseRow() {}
}
