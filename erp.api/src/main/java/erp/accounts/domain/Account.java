package erp.accounts.domain;

import erp.shared.domain.Result;
import erp.shared.domain.Versioned;
import java.util.Set;
import java.util.UUID;

/** Changing an account to what it already is changes nothing and is not an error. */
public record Account(
        UUID id,
        String email,
        String name,
        AccountStatus status,
        Set<Role> roles,
        boolean mustChangePassword,
        long version)
        implements Versioned {

    public Account {
        roles = Set.copyOf(roles);
    }

    public Result<Account> changeDetails(AccountDetails details) {
        return Result.ok(
                new Account(
                        id,
                        details.email(),
                        details.name(),
                        status,
                        roles,
                        mustChangePassword,
                        version));
    }

    /** Nobody changes their own roles, so nobody can give themselves more rights. */
    public Result<Account> changeRoles(UUID actor, Set<Role> newRoles) {
        if (roles.equals(newRoles)) {
            return Result.ok(this);
        }
        return actor.equals(id)
                ? Result.refused(AccountErrors.OWN_ROLES)
                : Result.ok(
                        new Account(
                                id, email, name, status, newRoles, mustChangePassword, version));
    }

    public Result<Account> block(UUID actor) {
        return changeStatus(actor, AccountStatus.BLOCKED);
    }

    public Result<Account> unblock(UUID actor) {
        return changeStatus(actor, AccountStatus.ACTIVE);
    }

    /** Nobody gives a temporary password to themselves: the current one would not be needed. */
    public Result<Account> requirePasswordChange(UUID actor) {
        return actor.equals(id)
                ? Result.refused(AccountErrors.OWN_PASSWORD)
                : Result.ok(new Account(id, email, name, status, roles, true, version));
    }

    /** Repetition is checked first: it changes nothing, so it does not matter who asks. */
    private Result<Account> changeStatus(UUID actor, AccountStatus newStatus) {
        if (status == newStatus) {
            return Result.ok(this);
        }
        return actor.equals(id)
                ? Result.refused(AccountErrors.OWN_STATUS)
                : Result.ok(
                        new Account(
                                id, email, name, newStatus, roles, mustChangePassword, version));
    }
}
