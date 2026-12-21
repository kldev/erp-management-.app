package erp.probe.application;

import erp.probe.domain.ProbeDocument;
import erp.shared.application.WriteSession;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ChangeProbeDocument {

    private final ProbeDocuments documents;
    private final WriteSession writeSession;

    ChangeProbeDocument(ProbeDocuments documents, WriteSession writeSession) {
        this.documents = documents;
        this.writeSession = writeSession;
    }

    public Result<Long> approve(UUID id, long expectedVersion) {
        var found = documents.find(id);
        if (found.isEmpty()) {
            return Result.refused(GeneralErrors.NOT_FOUND);
        }
        var document = found.get();
        return switch (document.approve()) {
            case Result.Refused<ProbeDocument>(var refusal) -> Result.refused(refusal);
            case Result.Ok<ProbeDocument>(var approved) when approved.equals(document) ->
                    Result.ok(document.version());
            case Result.Ok<ProbeDocument>(var approved) ->
                    Result.ok(
                            writeSession.execute(
                                    () -> documents.saveApproved(approved, expectedVersion)));
        };
    }

    public Result<Long> rename(UUID id, String number, long expectedVersion) {
        var found = documents.find(id);
        if (found.isEmpty()) {
            return Result.refused(GeneralErrors.NOT_FOUND);
        }
        return switch (found.get().rename(number)) {
            case Result.Refused<ProbeDocument>(var refusal) -> Result.refused(refusal);
            case Result.Ok<ProbeDocument>(var renamed) ->
                    Result.ok(
                            writeSession.execute(
                                    () -> documents.saveRenamed(renamed, expectedVersion)));
        };
    }
}
