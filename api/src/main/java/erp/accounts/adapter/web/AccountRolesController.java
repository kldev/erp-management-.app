package erp.accounts.adapter.web;

import static erp.accounts.adapter.web.AccountResponses.version;

import erp.accounts.adapter.web.AccountResponses.VersionResponse;
import erp.accounts.application.ChangeAccountRoles;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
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
class AccountRolesController {

    /** The whole set of roles, not a change of one. */
    record RolesRequest(Long version, List<String> roles) {}

    private final ChangeAccountRoles changeAccountRoles;

    AccountRolesController(ChangeAccountRoles changeAccountRoles) {
        this.changeAccountRoles = changeAccountRoles;
    }

    @PutMapping("/{id}/roles")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    ResponseEntity<VersionResponse> changeRoles(
            @PathVariable UUID id, @RequestBody RolesRequest request) {
        return version(changeAccountRoles.handle(id, request.version(), request.roles()));
    }
}
