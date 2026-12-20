package erp.probe.adapter.db;

import erp.probe.application.ProbeDocuments;
import erp.probe.domain.ProbeDocument;
import erp.probe.domain.ProbeStatus;
import erp.shared.application.Chunk;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class DbProbeDocuments implements ProbeDocuments {

    private final ProbeDocumentRows rows;
    private final JdbcClient db;

    DbProbeDocuments(ProbeDocumentRows rows, @Qualifier("writeJdbc") JdbcClient db) {
        this.rows = rows;
        this.db = db;
    }

    @Override
    public Optional<ProbeDocument> find(UUID id) {
        return rows.findById(id).map(DbProbeDocuments::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Chunk<ProbeDocument> list(ProbeStatus status, int page, int size) {
        Specification<ProbeDocumentRow> filter =
                (row, _, where) ->
                        status == null
                                ? where.conjunction()
                                : where.equal(row.get("status"), toDb(status));
        var pageable = PageRequest.of(page, size, Sort.by("number", "id"));
        var slice = rows.findBy(filter, query -> query.slice(pageable));
        return new Chunk<>(
                slice.getContent().stream().map(DbProbeDocuments::toDomain).toList(),
                slice.hasNext());
    }

    @Override
    public long saveApproved(ProbeDocument document, long expectedVersion) {
        return new ProbeDocumentApprove(document.id(), expectedVersion).call(db);
    }

    @Override
    public long saveRenamed(ProbeDocument document, long expectedVersion) {
        return new ProbeDocumentRename(document.id(), expectedVersion, document.number()).call(db);
    }

    private static ProbeDocument toDomain(ProbeDocumentRow row) {
        return new ProbeDocument(
                row.id,
                row.number,
                ProbeStatus.valueOf(row.status.toUpperCase(Locale.ROOT)),
                row.version);
    }

    private static String toDb(ProbeStatus status) {
        return status.name().toLowerCase(Locale.ROOT);
    }
}
