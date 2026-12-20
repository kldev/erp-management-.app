package erp.accounts.adapter.web;

import erp.accounts.application.Accounts;
import erp.accounts.application.ManageAccounts;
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
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
class AccountController {

    record CreateRequest(String email, String name, List<String> roles, String temporaryPassword) {

        /** A record prints all its fields, and a password must not get to a log. */
        @Override
        public String toString() {
            return "CreateRequest";
        }
    }

    record ChangeRequest(Long version, String email, String name) {}

    record RolesRequest(Long version, List<String> roles) {}

    record VersionRequest(Long version) {}

    record TemporaryPasswordRequest(Long version, String temporaryPassword) {

        @Override
        public String toString() {
            return "TemporaryPasswordRequest";
        }
    }

    record CreatedResponse(UUID id, long version) {}

    record VersionResponse(long version) {}

    record AccountResponse(
            UUID id,
            String email,
            String name,
            String status,
            List<String> roles,
            boolean mustChangePassword,
            long version) {

        static AccountResponse of(Account account) {
            return new AccountResponse(
                    account.id(),
                    account.email(),
                    account.name(),
                    account.status().code(),
                    account.roles().stream().map(Role::code).sorted().toList(),
                    account.mustChangePassword(),
                    account.version());
        }
    }

    private final Accounts accounts;
    private final ManageAccounts manage;

    AccountController(Accounts accounts, ManageAccounts manage) {
        this.accounts = accounts;
        this.manage = manage;
    }

    @GetMapping
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    ResponseEntity<Chunk<AccountResponse>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String role,
            @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return Problems.respond(
                filter(search, status, role),
                filter ->
                        ResponseEntity.ok(
                                accounts.list(filter, page, size).map(AccountResponse::of)));
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    ResponseEntity<AccountResponse> get(@PathVariable UUID id) {
        Result<Account> found =
                accounts.find(id)
                        .map(Result::ok)
                        .orElseGet(() -> Result.refused(GeneralErrors.NOT_FOUND));
        return Problems.respond(found, account -> ResponseEntity.ok(AccountResponse.of(account)));
    }

    @PostMapping
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    ResponseEntity<CreatedResponse> create(@RequestBody CreateRequest request) {
        return Problems.respond(
                manage.create(
                        request.email(),
                        request.name(),
                        request.roles(),
                        request.temporaryPassword()),
                id ->
                        ResponseEntity.created(URI.create("/api/accounts/" + id))
                                .body(new CreatedResponse(id, 1)));
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    ResponseEntity<VersionResponse> change(
            @PathVariable UUID id, @RequestBody ChangeRequest request) {
        return version(
                manage.changeDetails(id, request.version(), request.email(), request.name()));
    }

    @PutMapping("/{id}/roles")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    ResponseEntity<VersionResponse> changeRoles(
            @PathVariable UUID id, @RequestBody RolesRequest request) {
        return version(manage.changeRoles(id, request.version(), request.roles()));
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

    @PutMapping("/{id}/temporary-password")
    @RequirePermission(Permission.ACCOUNTS_MANAGE)
    ResponseEntity<VersionResponse> giveTemporaryPassword(
            @PathVariable UUID id, @RequestBody TemporaryPasswordRequest request) {
        return version(
                manage.giveTemporaryPassword(id, request.version(), request.temporaryPassword()));
    }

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

    private static ResponseEntity<VersionResponse> version(Result<Long> result) {
        return Problems.respond(result, version -> ResponseEntity.ok(new VersionResponse(version)));
    }
}
