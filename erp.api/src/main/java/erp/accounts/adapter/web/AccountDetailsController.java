package erp.accounts.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.accounts.application.ChangeAccountDetails;
import erp.accounts.domain.AccountDetails;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Email;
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
class AccountDetailsController {

    record ChangeAccountRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(
                            description = "Used to sign in, unique regardless of case",
                            maxLength = Email.MAX_LENGTH)
                    String email,
            @Schema(
                            description = "First and last name, shown on documents",
                            maxLength = AccountDetails.MAX_NAME)
                    String name) {}

    private final ChangeAccountDetails changeAccountDetails;

    AccountDetailsController(ChangeAccountDetails changeAccountDetails) {
        this.changeAccountDetails = changeAccountDetails;
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    @Operation(summary = "Change the e-mail and name of an account")
    ResponseEntity<VersionResponse> changeAccount(
            @Parameter(description = "Account to change") @PathVariable UUID id,
            @RequestBody ChangeAccountRequest request) {
        return version(
                changeAccountDetails.handle(
                        id, request.version(), request.email(), request.name()));
    }
}
