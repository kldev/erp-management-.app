package erp.invoicing.adapter.db;

import java.util.UUID;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.invoice_list. Extends Repository, not JpaRepository, so there is no save. */
@Transactional(readOnly = true)
interface InvoiceListView extends Repository<InvoiceListRow, UUID> {

    boolean existsByOrderIdAndStatusNot(UUID orderId, String status);
}
