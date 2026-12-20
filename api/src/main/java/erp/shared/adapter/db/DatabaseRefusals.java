package erp.shared.adapter.db;

import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Refusal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.postgresql.util.PSQLException;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/** Turns a database error into a refusal, if any module declared one. */
@Component
class DatabaseRefusals {

    private static final String UNIQUE_VIOLATION = "23505";

    private final Map<String, Refusal> refusals;

    DatabaseRefusals(List<DatabaseRefusal> declared) {
        // Two modules declaring the same key stop the application here.
        refusals =
                Stream.concat(
                                Stream.of(
                                        DatabaseRefusal.forState(
                                                "ER002", GeneralErrors.STALE_VERSION)),
                                declared.stream())
                        .collect(
                                Collectors.toUnmodifiableMap(
                                        DatabaseRefusal::key, DatabaseRefusal::refusal));
    }

    Optional<Refusal> find(DataAccessException exception) {
        if (!(exception.getMostSpecificCause() instanceof PSQLException cause)
                || cause.getSQLState() == null) {
            return Optional.empty();
        }
        if (!UNIQUE_VIOLATION.equals(cause.getSQLState())) {
            return Optional.ofNullable(refusals.get(cause.getSQLState()));
        }
        var details = cause.getServerErrorMessage();
        return details == null || details.getConstraint() == null
                ? Optional.empty()
                : Optional.ofNullable(refusals.get(details.getConstraint()));
    }
}
