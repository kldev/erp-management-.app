package erp.probe.adapter.db;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Extends Repository, not JpaRepository, so there is no save. */
@Transactional(readOnly = true)
interface ProbeDocumentRows
        extends Repository<ProbeDocumentRow, UUID>, JpaSpecificationExecutor<ProbeDocumentRow> {

    Optional<ProbeDocumentRow> findById(UUID id);
}
