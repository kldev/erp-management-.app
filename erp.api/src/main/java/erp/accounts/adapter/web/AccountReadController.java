package erp.accounts.adapter.web;

import erp.accounts.application.Accounts;
import erp.accounts.domain.Account;
import erp.accounts.domain.AccountErrors;
import erp.accounts.domain.AccountStatus;
import erp.accounts.domain.Role;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.application.Chunk;
import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Permission;
import erp.shared.domain.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "accounts")
class AccountReadController {

    private final Accounts accounts;

    AccountReadController(Accounts accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    @Operation(
            summary = "List accounts",
            description =
                    "A page and the information whether there is another one, without the total.")
    ResponseEntity<Chunk<AccountResponse>> listAccounts(
            @Parameter(description = "Part of the name or e-mail") @RequestParam(required = false)
                    String search,
            @Parameter(description = "Only accounts with this status")
                    @RequestParam(required = false)
                    String status,
            @Parameter(description = "Only accounts with this role") @RequestParam(required = false)
                    String role,
            @Parameter(description = "Page, counted from 0")
                    @RequestParam(defaultValue = "0")
                    @Min(0)
                    @Max(10_000)
                    int page,
            @Parameter(description = "Accounts on a page")
                    @RequestParam(defaultValue = "20")
                    @Min(1)
                    @Max(100)
                    int size) {
        return Problems.respond(
                filter(search, status, role),
                filter ->
                        ResponseEntity.ok(
                                accounts.list(filter, page, size).map(AccountResponse::of)));
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    @Operation(summary = "Get an account")
    ResponseEntity<AccountResponse> getAccount(
            @Parameter(description = "Account to read") @PathVariable UUID id) {
        Result<Account> found =
                accounts.find(id)
                        .map(Result::ok)
                        .orElseGet(() -> Result.refused(GeneralErrors.NOT_FOUND));
        return Problems.respond(found, account -> ResponseEntity.ok(AccountResponse.of(account)));
    }

    /** Codes of the address are checked here, because the domain gets only known values. */
    private static Result<Accounts.Filter> filter(String search, String status, String role) {
        var checks = new Checks();
        var text = search == null || search.isBlank() ? null : checks.text("search", search, 200);
        var knownStatus = status == null ? null : AccountStatus.of(status).orElse(null);
        if (status != null && knownStatus == null) {
            checks.add("status", GeneralErrors.INVALID_FORMAT);
        }
        var knownRole = role == null ? null : Role.of(role).orElse(null);
        if (role != null && knownRole == null) {
            checks.add("role", AccountErrors.UNKNOWN_ROLE);
        }
        return checks.failed()
                ? checks.refused()
                : Result.ok(new Accounts.Filter(text, knownStatus, knownRole));
    }
}
