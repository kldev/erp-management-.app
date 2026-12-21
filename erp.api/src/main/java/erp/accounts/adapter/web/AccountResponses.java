package erp.accounts.adapter.web;

import erp.accounts.domain.Account;
import erp.accounts.domain.Role;
import erp.shared.adapter.web.Problems;
import erp.shared.domain.Result;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;

/** Responses shared by the account endpoints. */
final class AccountResponses {

    private AccountResponses() {}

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

    /** Every change of an existing account requires a version and returns the new one. */
    record VersionRequest(Long version) {}

    record VersionResponse(long version) {}

    static ResponseEntity<VersionResponse> version(Result<Long> result) {
        return Problems.respond(result, version -> ResponseEntity.ok(new VersionResponse(version)));
    }
}
