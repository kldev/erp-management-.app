package erp.accounts.application;

import erp.shared.application.Actor;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Blocking ends all sessions of the person. The database keeps the last active administrator. */
@Service
public class ChangeAccountStatus {

    private final Accounts accounts;
    private final AggregateChange change;

    ChangeAccountStatus(Accounts accounts, AggregateChange change) {
        this.accounts = accounts;
        this.change = change;
    }

    public Result<Long> block(UUID id, Long version) {
        return change.apply(
                versionChecks(version),
                () -> accounts.find(id),
                account -> account.block(Actor.current().id()),
                account -> accounts.block(id, version));
    }

    public Result<Long> unblock(UUID id, Long version) {
        return change.apply(
                versionChecks(version),
                () -> accounts.find(id),
                account -> account.unblock(Actor.current().id()),
                account -> accounts.unblock(id, version));
    }

    private static Checks versionChecks(Long version) {
        var checks = new Checks();
        checks.required("version", version);
        return checks;
    }
}
