package erp.accounts.application;

import erp.accounts.domain.AccountDetails;
import erp.shared.application.Actor;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Replaces the whole set of roles. The database keeps the last active administrator. */
@Service
public class ChangeAccountRoles {

    private final Accounts accounts;
    private final AggregateChange change;

    ChangeAccountRoles(Accounts accounts, AggregateChange change) {
        this.accounts = accounts;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, List<String> roleCodes) {
        var checks = new Checks();
        checks.required("version", version);
        var roles = AccountDetails.checkRoles(checks, roleCodes);
        return change.apply(
                checks,
                () -> accounts.find(id),
                account -> account.changeRoles(Actor.current().id(), roles),
                account -> accounts.saveRoles(account, version));
    }
}
