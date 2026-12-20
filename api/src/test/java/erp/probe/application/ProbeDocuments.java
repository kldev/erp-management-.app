package erp.probe.application;

import erp.probe.domain.ProbeDocument;
import erp.probe.domain.ProbeStatus;
import erp.shared.application.Chunk;
import java.util.Optional;
import java.util.UUID;

/** Port. The save methods need an open write session and return the new version. */
public interface ProbeDocuments {

    Optional<ProbeDocument> find(UUID id);

    /** A null status means all of them. */
    Chunk<ProbeDocument> list(ProbeStatus status, int page, int size);

    long saveApproved(ProbeDocument document, long expectedVersion);

    long saveRenamed(ProbeDocument document, long expectedVersion);
}
