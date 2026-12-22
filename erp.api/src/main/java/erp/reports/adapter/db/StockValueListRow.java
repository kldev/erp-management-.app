package erp.reports.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.stock_value_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "stock_value_list")
class StockValueListRow {

    @Id UUID productId;

    UUID categoryId;
    String categoryName;
    int quantity;
    BigDecimal value;

    protected StockValueListRow() {}
}
