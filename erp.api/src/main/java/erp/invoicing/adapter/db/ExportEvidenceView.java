package erp.invoicing.adapter.db;

import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the view app.export_evidence_list. Extends Repository, not JpaRepository, so there is no
 * save.
 */
@Transactional(readOnly = true)
interface ExportEvidenceView extends Repository<ExportEvidenceRow, UUID> {

    List<ExportEvidenceRow> findByInvoiceIdOrderByAddedAtAscIdAsc(UUID invoiceId);
}
