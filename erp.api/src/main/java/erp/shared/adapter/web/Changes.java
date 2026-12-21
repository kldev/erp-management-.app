package erp.shared.adapter.web;

import erp.shared.domain.Result;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import org.springframework.http.ResponseEntity;

/** Requests and responses of changes, the same in every module. */
public final class Changes {

    public static final String VERSION = "Version the person saw. An older one is refused";

    private Changes() {}

    public record CreatedResponse(
            @Schema(description = "Identifier of the new object") UUID id,
            @Schema(description = "Its first version") long version) {}

    /** For changes that need nothing but the version the person saw. */
    public record VersionRequest(@Schema(description = VERSION) Long version) {}

    /** Every change of an existing object returns its new version. */
    public record VersionResponse(
            @Schema(description = "Version after the change. The same when nothing changed")
                    long version) {}

    public static ResponseEntity<VersionResponse> version(Result<Long> result) {
        return Problems.respond(result, version -> ResponseEntity.ok(new VersionResponse(version)));
    }
}
