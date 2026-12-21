package erp.shared.adapter.web;

import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.http.ResponseEntity;

/** Requests and responses of changes, the same in every module. */
public final class Changes {

    private Changes() {}

    public record CreatedResponse(UUID id, long version) {}

    /** For changes that need nothing but the version the person saw. */
    public record VersionRequest(Long version) {}

    /** Every change of an existing object returns its new version. */
    public record VersionResponse(long version) {}

    public static ResponseEntity<VersionResponse> version(Result<Long> result) {
        return Problems.respond(result, version -> ResponseEntity.ok(new VersionResponse(version)));
    }
}
