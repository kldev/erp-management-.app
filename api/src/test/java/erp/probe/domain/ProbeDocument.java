package erp.probe.domain;

import erp.shared.domain.Result;
import java.util.UUID;

public record ProbeDocument(UUID id, String number, ProbeStatus status, long version) {

    /** Approving again changes nothing and is not an error. */
    public Result<ProbeDocument> approve() {
        return switch (status) {
            case APPROVED -> Result.ok(this);
            case DRAFT -> Result.ok(new ProbeDocument(id, number, ProbeStatus.APPROVED, version));
            case CANCELLED -> Result.refused(ProbeErrors.NOT_DRAFT);
        };
    }

    public Result<ProbeDocument> rename(String newNumber) {
        return status == ProbeStatus.DRAFT
                ? Result.ok(new ProbeDocument(id, newNumber, status, version))
                : Result.refused(ProbeErrors.NOT_DRAFT);
    }
}
