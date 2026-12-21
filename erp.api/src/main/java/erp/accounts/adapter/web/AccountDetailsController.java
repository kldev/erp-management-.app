package erp.accounts.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.accounts.application.ChangeAccountDetails;
import erp.shared.adapter.web.Changes.VersionResponse;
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

    record ChangeAccountRequest(Long version, String email, String name) {}

    private final ChangeAccountDetails changeAccountDetails;

    AccountDetailsController(ChangeAccountDetails changeAccountDetails) {
        this.changeAccountDetails = changeAccountDetails;
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    ResponseEntity<VersionResponse> changeAccount(
            @PathVariable UUID id, @RequestBody ChangeAccountRequest request) {
        return version(
                changeAccountDetails.handle(
                        id, request.version(), request.email(), request.name()));
    }
}
