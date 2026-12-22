package erp.invoicing.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.export_evidence_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "export_evidence_list")
class ExportEvidenceRow {

    @Id UUID id;

    UUID invoiceId;
    String kind;
    String documentNumber;
    LocalDate documentDate;
    Instant addedAt;
    String addedByName;

    protected ExportEvidenceRow() {}
}
