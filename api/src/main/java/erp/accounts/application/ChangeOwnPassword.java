package erp.accounts.application;

import erp.accounts.domain.AccountErrors;
import erp.accounts.domain.PasswordPolicy;
import erp.shared.application.Actor;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import org.springframework.stereotype.Service;

@Service
public class ChangeOwnPassword {

    private final Accounts accounts;
    private final Sessions sessions;
    private final PasswordHasher hasher;
    private final PasswordPolicy passwordPolicy;
    private final WriteSession writeSession;

    ChangeOwnPassword(
            Accounts accounts,
            Sessions sessions,
            PasswordHasher hasher,
            PasswordPolicy passwordPolicy,
            WriteSession writeSession) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.hasher = hasher;
        this.passwordPolicy = passwordPolicy;
        this.writeSession = writeSession;
    }

    /** The current session stays, the others end. */
    public Result<Boolean> handle(String current, String replacement, String sessionKey) {
        var checks = new Checks();
        checks.required("currentPassword", current);
        passwordPolicy.check(checks, "newPassword", replacement);
        if (!checks.failed() && replacement.equals(current)) {
            checks.add("newPassword", AccountErrors.WEAK_PASSWORD);
        }
        if (checks.failed()) {
            return checks.refused();
        }

        // Two write sessions with the slow comparison between them, outside any transaction.
        var currentHash = writeSession.execute(accounts::ownPasswordHash);
        if (!hasher.matches(current, currentHash.orElse(null))) {
            // A stolen session must not be a way to guess the password.
            sessions.wrongPassword(Actor.current().id());
            return wrongCurrentPassword();
        }
        var newHash = hasher.hash(replacement);
        var changed =
                writeSession.execute(() ->
                        accounts.changeOwnPassword(currentHash.orElseThrow(), newHash, sessionKey));
        // False means that somebody changed the password in the meantime.
        return changed ? Result.ok(true) : wrongCurrentPassword();
    }

    private static Result<Boolean> wrongCurrentPassword() {
        var checks = new Checks();
        checks.add("currentPassword", AccountErrors.WRONG_CURRENT_PASSWORD);
        return checks.refused();
    }
}
