package erp.accounts.adapter.web;

import static erp.accounts.adapter.web.AccountResponses.version;

import erp.accounts.adapter.web.AccountResponses.VersionResponse;
import erp.accounts.application.GiveTemporaryPassword;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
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

    record TemporaryPasswordRequest(Long version, String temporaryPassword) {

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
    ResponseEntity<VersionResponse> giveTemporaryPassword(
            @PathVariable UUID id, @RequestBody TemporaryPasswordRequest request) {
        return version(
                giveTemporaryPassword.handle(id, request.version(), request.temporaryPassword()));
    }
}
