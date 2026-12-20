package erp.accounts.application;

import erp.accounts.domain.AccountErrors;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.stereotype.Service;

@Service
public class SignIn {

    private static final int KEY_BYTES = 32;
    private static final int MAX_EMAIL = 254;

    private final Sessions sessions;
    private final PasswordHasher hasher;
    private final SecureRandom random = new SecureRandom();

    SignIn(Sessions sessions, PasswordHasher hasher) {
        this.sessions = sessions;
        this.hasher = hasher;
    }

    /** Returns the key of the new session. All the reasons of a refusal look the same. */
    public Result<String> handle(String email, String password) {
        var checks = new Checks();
        var login = checks.text("email", email, MAX_EMAIL);
        checks.required("password", password);
        if (checks.failed()) {
            return checks.refused();
        }

        // 1. A short transaction reads the hash of the password.
        var candidate = sessions.findCandidate(login);
        // 2. Comparing takes long, so no database connection is held here. It runs also without
        // a candidate, so the time of the answer does not tell whether the account exists.
        var matches =
                hasher.matches(
                        password, candidate.map(Sessions.Candidate::passwordHash).orElse(null));
        if (candidate.isEmpty()) {
            return Result.refused(AccountErrors.INVALID_CREDENTIALS);
        }
        if (!matches) {
            sessions.wrongPassword(candidate.get().accountId());
            return Result.refused(AccountErrors.INVALID_CREDENTIALS);
        }
        // 3. Another short transaction checks the account again and opens the session.
        var key = newKey();
        return sessions.open(candidate.get(), key)
                ? Result.ok(key)
                : Result.refused(AccountErrors.INVALID_CREDENTIALS);
    }

    private String newKey() {
        var bytes = new byte[KEY_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
