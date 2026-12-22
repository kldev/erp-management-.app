package erp.reports.adapter.db;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.receivable_list. Extends Repository, so there is no save. */
@Transactional(readOnly = true)
interface ReceivableListView extends Repository<ReceivableListRow, UUID> {

    record DueSum(UUID customerId, String customerName, LocalDate dueDate, BigDecimal gross) {}

    @Query(
            """
            select row.customerId, row.customerName, row.dueDate, sum(row.gross)
            from ReceivableListRow row
            group by row.customerId, row.customerName, row.dueDate
            order by row.customerName, row.customerId, row.dueDate
            """)
    List<DueSum> sumByCustomerAndDueDate();
}
