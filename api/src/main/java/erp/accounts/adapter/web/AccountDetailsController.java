package erp.accounts.adapter.web;

import static erp.accounts.adapter.web.AccountResponses.version;

import erp.accounts.adapter.web.AccountResponses.VersionResponse;
import erp.accounts.application.ManageAccounts;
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
class AccountDetailsController {

    record ChangeRequest(Long version, String email, String name) {}

    private final ManageAccounts manage;

    AccountDetailsController(ManageAccounts manage) {
        this.manage = manage;
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    ResponseEntity<VersionResponse> change(
            @PathVariable UUID id, @RequestBody ChangeRequest request) {
        return version(
                manage.changeDetails(id, request.version(), request.email(), request.name()));
    }
}
