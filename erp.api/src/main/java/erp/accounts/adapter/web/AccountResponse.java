package erp.accounts.adapter.web;

import erp.accounts.domain.Account;
import erp.accounts.domain.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

record AccountResponse(
        @Schema(description = "Identifier") UUID id,
        @Schema(description = "Used to sign in") String email,
        @Schema(description = "First and last name") String name,
        @Schema(description = "A blocked account cannot sign in") String status,
        @Schema(description = "Roles in alphabetical order") List<String> roles,
        @Schema(description = "The password is temporary") boolean mustChangePassword,
        @Schema(description = "Send it back with a change") long version) {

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
