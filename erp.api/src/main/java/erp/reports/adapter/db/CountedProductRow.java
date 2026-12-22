package erp.reports.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * What the dashboard needs from a row of the view app.product_stock. The list of products takes the
 * same column from it, and joins much more. Read only.
 */
@Entity
@Immutable
@Table(schema = "app", name = "product_stock")
class CountedProductRow {

    @Id UUID productId;

    boolean low;

    protected CountedProductRow() {}
}
