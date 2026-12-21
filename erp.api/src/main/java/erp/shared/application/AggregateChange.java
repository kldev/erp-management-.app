package erp.shared.application;

import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import erp.shared.domain.Versioned;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToLongFunction;
import org.springframework.stereotype.Component;

/**
 * The common course of a change of an existing object: data, existence, decision of the domain, and
 * at the end the version, which only the database can compare safely.
 */
@Component
public class AggregateChange {

    private final WriteSession writeSession;

    AggregateChange(WriteSession writeSession) {
        this.writeSession = writeSession;
    }

    /** Returns the new version, or the current one when nothing had to change. */
    public <T extends Versioned> Result<Long> apply(
            Checks checks,
            Supplier<Optional<T>> find,
            Function<T, Result<T>> decide,
            ToLongFunction<T> save) {
        if (checks.failed()) {
            return checks.refused();
        }
        var found = find.get();
        if (found.isEmpty()) {
            return Result.refused(GeneralErrors.NOT_FOUND);
        }
        var current = found.get();
        return switch (decide.apply(current)) {
            case Result.Refused<T>(var refusal) -> Result.refused(refusal);
            // Already in the requested state: a success without a write, also with an old version.
            case Result.Ok<T>(var changed) when changed.equals(current) ->
                    Result.ok(current.version());
            case Result.Ok<T>(var changed) ->
                    Result.ok(writeSession.execute(() -> save.applyAsLong(changed)));
        };
    }
}
