package erp.accounts.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.accounts.application.ChangeAccountRoles;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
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
    record AccountRolesRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(description = "All roles of the account, at least one") List<String> roles) {}

    private final ChangeAccountRoles changeAccountRoles;

    AccountRolesController(ChangeAccountRoles changeAccountRoles) {
        this.changeAccountRoles = changeAccountRoles;
    }

    @PutMapping("/{id}/roles")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    @Operation(
            summary = "Change the roles of an account",
            description =
                    "Replaces the whole set and works from the next request of that person. Nobody changes their own roles, and one active administrator always stays.")
    ResponseEntity<VersionResponse> changeAccountRoles(
            @Parameter(description = "Account to change") @PathVariable UUID id,
            @RequestBody AccountRolesRequest request) {
        return version(changeAccountRoles.handle(id, request.version(), request.roles()));
    }
}
