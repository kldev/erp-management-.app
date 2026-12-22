package erp.invoicing.adapter.db;

import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the view app.invoice_line_list. Extends Repository, not JpaRepository, so there is no save.
 */
@Transactional(readOnly = true)
interface InvoiceLineView extends Repository<InvoiceLineRow, InvoiceLineRow.Key> {

    List<InvoiceLineRow> findByInvoiceIdOrderByPosition(UUID invoiceId);
}
