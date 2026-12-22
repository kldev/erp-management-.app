package erp.reports.adapter.db;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Counts rows of the views behind the lists. The conditions are those of the filters there. */
@Transactional(readOnly = true)
interface WaitingView extends Repository<CountedInvoiceRow, UUID> {

    record OverdueSum(long count, BigDecimal gross) {}

    @Query("select count(row) from CountedOrderRow row where row.status = 'pending'")
    long ordersToShip();

    @Query(
            "select count(row) from CountedOrderRow row"
                    + " where row.invoiceId is null and row.status <> 'cancelled'")
    long ordersToInvoice();

    @Query("select count(row) from CountedProductRow row where row.lowStock")
    long productsLowOnStock();

    @Query("select count(row) from CountedPurchaseRow row where row.status = 'submitted'")
    long purchasesToApprove();

    @Query("select count(row) from CountedPurchaseRow row where row.status = 'approved'")
    long purchasesToReceive();

    @Query("select count(row) from CountedInvoiceRow row where row.status = 'draft'")
    long invoiceDrafts();

    @Query("select count(row) from CountedInvoiceRow row where row.evidenceMissing")
    long invoicesWithoutEvidence();

    @Query(
            """
            select count(row), coalesce(sum(receivable.gross), 0)
            from CountedInvoiceRow row
            join ReceivableListRow receivable on receivable.invoiceId = row.id
            where row.overdue
            """)
    OverdueSum overdueInvoices();
}
