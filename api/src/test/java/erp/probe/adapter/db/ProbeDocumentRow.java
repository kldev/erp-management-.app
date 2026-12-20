package erp.probe.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.probe_document_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "probe_document_list")
class ProbeDocumentRow {

    @Id UUID id;

    String number;
    String status;
    long version;

    protected ProbeDocumentRow() {}
}
