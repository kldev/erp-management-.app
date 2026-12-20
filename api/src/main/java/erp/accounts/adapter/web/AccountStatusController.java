package erp.accounts.adapter.web;

import static erp.accounts.adapter.web.AccountResponses.version;

import erp.accounts.adapter.web.AccountResponses.VersionRequest;
import erp.accounts.adapter.web.AccountResponses.VersionResponse;
import erp.accounts.application.ManageAccounts;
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

    private final ManageAccounts manage;

    AccountStatusController(ManageAccounts manage) {
        this.manage = manage;
    }

    @PostMapping("/{id}/block")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    ResponseEntity<VersionResponse> block(
            @PathVariable UUID id, @RequestBody VersionRequest request) {
        return version(manage.block(id, request.version()));
    }

    @PostMapping("/{id}/unblock")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    ResponseEntity<VersionResponse> unblock(
            @PathVariable UUID id, @RequestBody VersionRequest request) {
        return version(manage.unblock(id, request.version()));
    }
}
