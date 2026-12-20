package erp.accounts.application;

import erp.accounts.domain.Account;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/**
 * The common course of a change of an existing account: data, existence, decision of the domain,
 * and at the end the version, which only the database can compare safely.
 */
@Component
class AccountChange {

    private final Accounts accounts;
    private final WriteSession writeSession;

    AccountChange(Accounts accounts, WriteSession writeSession) {
        this.accounts = accounts;
        this.writeSession = writeSession;
    }

    /** Returns the new version, or the current one when nothing had to change. */
    Result<Long> apply(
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
            case Result.Ok<Account>(var changed) ->
                    Result.ok(writeSession.execute(() -> save.apply(changed)));
        };
    }
}
