package erp.accounts.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.accounts.application.GiveTemporaryPassword;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "accounts")
class TemporaryPasswordController {

    record TemporaryPasswordRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(
                            description =
                                    "The person must change it after signing in. The shortest length is a setting, the longest is 72 bytes")
                    String temporaryPassword) {

        /** A record prints all its fields, and a password must not get to a log. */
        @Override
        public String toString() {
            return "TemporaryPasswordRequest";
        }
    }

    private final GiveTemporaryPassword giveTemporaryPassword;

    TemporaryPasswordController(GiveTemporaryPassword giveTemporaryPassword) {
        this.giveTemporaryPassword = giveTemporaryPassword;
    }

    @PutMapping("/{id}/temporary-password")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    @Operation(
            summary = "Give a temporary password",
            description =
                    "Ends all sessions of the person and the pause after wrong passwords. Not for the own account.")
    ResponseEntity<VersionResponse> giveTemporaryPassword(
            @Parameter(description = "Account to change") @PathVariable UUID id,
            @RequestBody TemporaryPasswordRequest request) {
        return version(
                giveTemporaryPassword.handle(id, request.version(), request.temporaryPassword()));
    }
}
