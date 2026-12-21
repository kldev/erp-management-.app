package erp.accounts.adapter.web;

import erp.accounts.domain.Account;
import erp.accounts.domain.Role;
import java.util.List;
import java.util.UUID;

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
