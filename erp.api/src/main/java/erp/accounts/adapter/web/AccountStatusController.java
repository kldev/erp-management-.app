package erp.accounts.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.accounts.application.ChangeAccountStatus;
import erp.shared.adapter.web.Changes.VersionRequest;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "accounts")
class AccountStatusController {

    private final ChangeAccountStatus changeAccountStatus;

    AccountStatusController(ChangeAccountStatus changeAccountStatus) {
        this.changeAccountStatus = changeAccountStatus;
    }

    @PostMapping("/{id}/block")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    ResponseEntity<VersionResponse> blockAccount(
            @PathVariable UUID id, @RequestBody VersionRequest request) {
        return version(changeAccountStatus.block(id, request.version()));
    }

    @PostMapping("/{id}/unblock")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    ResponseEntity<VersionResponse> unblockAccount(
            @PathVariable UUID id, @RequestBody VersionRequest request) {
        return version(changeAccountStatus.unblock(id, request.version()));
    }
}
