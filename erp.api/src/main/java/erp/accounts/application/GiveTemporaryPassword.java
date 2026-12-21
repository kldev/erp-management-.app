package erp.accounts.application;

import erp.accounts.domain.Account;
import erp.accounts.domain.PasswordPolicy;
import erp.shared.application.Actor;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Unlike other changes it is saved also when repeated, because the password may differ. It ends all
 * sessions of the person.
 */
@Service
public class GiveTemporaryPassword {

    private final Accounts accounts;
    private final PasswordHasher hasher;
    private final PasswordPolicy passwordPolicy;
    private final WriteSession writeSession;

    GiveTemporaryPassword(
            Accounts accounts,
            PasswordHasher hasher,
            PasswordPolicy passwordPolicy,
            WriteSession writeSession) {
        this.accounts = accounts;
        this.hasher = hasher;
        this.passwordPolicy = passwordPolicy;
        this.writeSession = writeSession;
    }

    public Result<Long> handle(UUID id, Long version, String password) {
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
                yield Result.ok(
                        writeSession.execute(
                                () -> accounts.saveTemporaryPassword(id, version, hash)));
            }
        };
    }
}
