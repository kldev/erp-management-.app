package erp.reports.adapter.db;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.stock_value_list. Extends Repository, so there is no save. */
@Transactional(readOnly = true)
interface StockValueListView extends Repository<StockValueListRow, UUID> {

    record CategorySum(UUID id, String name, long products, long pieces, BigDecimal value) {}

    @Query(
            """
            select row.categoryId, row.categoryName, count(row), sum(row.quantity), sum(row.value)
            from StockValueListRow row
            group by row.categoryId, row.categoryName
            order by sum(row.value) desc, row.categoryName
            """)
    List<CategorySum> sumByCategory();
}
