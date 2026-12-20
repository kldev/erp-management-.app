package erp.accounts.application;

import erp.accounts.domain.AccountDetails;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ChangeAccountDetails {

    private final Accounts accounts;
    private final AccountChange change;

    ChangeAccountDetails(Accounts accounts, AccountChange change) {
        this.accounts = accounts;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, String email, String name) {
        var checks = new Checks();
        checks.required("version", version);
        var details = AccountDetails.check(checks, email, name);
        return change.apply(
                checks,
                id,
                account -> account.changeDetails(details),
                account -> accounts.saveDetails(account, version));
    }
}
