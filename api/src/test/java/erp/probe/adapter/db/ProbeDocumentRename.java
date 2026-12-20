package erp.probe.adapter.db;

import erp.shared.adapter.db.Procedure;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

record ProbeDocumentRename(UUID id, long version, String number) implements Procedure<Long> {

    @Override
    public Long call(JdbcClient db) {
        return db.sql("call app.probe_document_rename(:id, :version, :number)")
                .param("id", id)
                .param("version", version)
                .param("number", number)
                .query(Long.class)
                .single();
    }
}
