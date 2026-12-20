package erp.accounts.application;

import erp.accounts.domain.AccountDetails;
import erp.accounts.domain.PasswordPolicy;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import erp.shared.domain.Uuid7;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class CreateAccount {

    private final Accounts accounts;
    private final PasswordHasher hasher;
    private final PasswordPolicy passwordPolicy;
    private final WriteSession writeSession;

    CreateAccount(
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
    public Result<UUID> handle(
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
}
