package erp.probe.adapter.db;

import erp.shared.adapter.db.Procedure;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

record ProbeDocumentApprove(UUID id, long version) implements Procedure<Long> {

    @Override
    public Long call(JdbcClient db) {
        return db.sql("call app.probe_document_approve(:id, :version)")
                .param("id", id)
                .param("version", version)
                .query(Long.class)
                .single();
    }
}
