package erp.accounts.application;

import erp.accounts.domain.Account;
import erp.accounts.domain.AccountDetails;
import erp.accounts.domain.PasswordPolicy;
import erp.shared.application.Actor;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import erp.shared.domain.Uuid7;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;

/** What an administrator does with accounts. Changes return the new version. */
@Service
public class ManageAccounts {

    private final Accounts accounts;
    private final PasswordHasher hasher;
    private final PasswordPolicy passwordPolicy;
    private final WriteSession writeSession;

    ManageAccounts(
            Accounts accounts,
            PasswordHasher hasher,
            PasswordPolicy passwordPolicy,
            WriteSession writeSession) {
        this.accounts = accounts;
        this.hasher = hasher;
        this.passwordPolicy = passwordPolicy;
        this.writeSession = writeSession;
    }

    /** Returns the identifier of the new account. Its version is 1. */
    public Result<UUID> create(
            String email, String name, List<String> roleCodes, String temporaryPassword) {
        var checks = new Checks();
        var details = AccountDetails.check(checks, email, name);
        var roles = AccountDetails.checkRoles(checks, roleCodes);
        passwordPolicy.check(checks, "temporaryPassword", temporaryPassword);
        if (checks.failed()) {
            return checks.refused();
        }
        var id = Uuid7.create();
        // Hashed before the transaction, because it is slow on purpose.
        var hash = hasher.hash(temporaryPassword);
        return Result.ok(
                writeSession.execute(() -> {
                    accounts.create(id, details, hash, roles);
                    return id;
                }));
    }

    public Result<Long> changeDetails(UUID id, Long version, String email, String name) {
        var checks = new Checks();
        checks.required("version", version);
        var details = AccountDetails.check(checks, email, name);
        return change(
                checks,
                id,
                account -> account.changeDetails(details),
                account -> accounts.saveDetails(account, version));
    }

    public Result<Long> changeRoles(UUID id, Long version, List<String> roleCodes) {
        var checks = new Checks();
        checks.required("version", version);
        var roles = AccountDetails.checkRoles(checks, roleCodes);
        return change(
                checks,
                id,
                account -> account.changeRoles(Actor.current().id(), roles),
                account -> accounts.saveRoles(account, version));
    }

    public Result<Long> block(UUID id, Long version) {
        var checks = new Checks();
        checks.required("version", version);
        return change(
                checks,
                id,
                account -> account.block(Actor.current().id()),
                account -> accounts.block(id, version));
    }

    public Result<Long> unblock(UUID id, Long version) {
        var checks = new Checks();
        checks.required("version", version);
        return change(
                checks,
                id,
                account -> account.unblock(Actor.current().id()),
                account -> accounts.unblock(id, version));
    }

    /** Unlike other changes it is saved also when repeated, because the password may differ. */
    public Result<Long> giveTemporaryPassword(UUID id, Long version, String password) {
        var checks = new Checks();
        checks.required("version", version);
        passwordPolicy.check(checks, "temporaryPassword", password);
        if (checks.failed()) {
            return checks.refused();
        }
        var found = accounts.find(id);
        if (found.isEmpty()) {
            return Result.refused(GeneralErrors.NOT_FOUND);
        }
        return switch (found.get().requirePasswordChange(Actor.current().id())) {
            case Result.Refused<Account>(var refusal) -> Result.refused(refusal);
            case Result.Ok<Account> _ -> {
                var hash = hasher.hash(password);
                yield save(() -> accounts.saveTemporaryPassword(id, version, hash));
            }
        };
    }

    /**
     * The order is the same for every change: data, existence, decision of the domain, and at the
     * end the version, which only the database can compare safely.
     */
    private Result<Long> change(
            Checks checks,
            UUID id,
            Function<Account, Result<Account>> decide,
            Function<Account, Long> save) {
        if (checks.failed()) {
            return checks.refused();
        }
        var found = accounts.find(id);
        if (found.isEmpty()) {
            return Result.refused(GeneralErrors.NOT_FOUND);
        }
        var account = found.get();
        return switch (decide.apply(account)) {
            case Result.Refused<Account>(var refusal) -> Result.refused(refusal);
            // Already in the requested state: a success without a write, also with an old version.
            case Result.Ok<Account>(var changed) when changed.equals(account) ->
                    Result.ok(account.version());
            case Result.Ok<Account>(var changed) -> save(() -> save.apply(changed));
        };
    }

    private Result<Long> save(Supplier<Long> work) {
        return Result.ok(writeSession.execute(work));
    }
}
