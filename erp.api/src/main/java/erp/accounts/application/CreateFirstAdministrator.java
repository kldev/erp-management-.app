package erp.accounts.application;

import erp.accounts.domain.AccountDetails;
import erp.accounts.domain.PasswordPolicy;
import erp.shared.application.Actor;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.Uuid7;
import java.util.Set;
import org.springframework.stereotype.Service;

/** Without it nobody could sign in to an empty system. */
@Service
public class CreateFirstAdministrator {

    public enum Outcome {
        CREATED,
        NOT_NEEDED,
        NOT_CONFIGURED
    }

    private final Accounts accounts;
    private final PasswordHasher hasher;
    private final PasswordPolicy passwordPolicy;
    private final WriteSession writeSession;

    CreateFirstAdministrator(
            Accounts accounts,
            PasswordHasher hasher,
            PasswordPolicy passwordPolicy,
            WriteSession writeSession) {
        this.accounts = accounts;
        this.hasher = hasher;
        this.passwordPolicy = passwordPolicy;
        this.writeSession = writeSession;
    }

    /** Fails on wrong configuration: it is better not to start than to start without anybody. */
    public Outcome handle(String email, String password) {
        if (accounts.anyExists()) {
            return Outcome.NOT_NEEDED;
        }
        if (email.isBlank() && password.isBlank()) {
            return Outcome.NOT_CONFIGURED;
        }
        var checks = new Checks();
        var details = AccountDetails.check(checks, email, "Administrator");
        passwordPolicy.check(checks, "password", password);
        if (checks.failed()) {
            throw new IllegalStateException(
                    "Wrong configuration of the first administrator: " + checks.errors());
        }
        var id = Uuid7.create();
        var hash = hasher.hash(password);
        // There is nobody else yet, so the new account creates itself.
        boolean created =
                Actor.<Boolean, RuntimeException>callAs(
                        new Actor(id, Set.of()),
                        () -> writeSession.execute(() -> accounts.createFirst(id, details, hash)));
        return created ? Outcome.CREATED : Outcome.NOT_NEEDED;
    }
}
