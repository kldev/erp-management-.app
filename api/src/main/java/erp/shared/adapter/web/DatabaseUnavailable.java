package erp.shared.adapter.web;

import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.util.Set;

/** Recognizes database errors that do not come from any rule and may pass when repeated. */
final class DatabaseUnavailable {

    private static final Set<String> STATES =
            Set.of(
                    "40P01", // deadlock
                    "55P03", // lock_timeout
                    "57014", // statement_timeout
                    "53300", // too many connections
                    "57P01", // the server is shutting down
                    "57P02", "57P03");

    private DatabaseUnavailable() {}

    static boolean isCauseOf(Throwable error) {
        for (var cause = error; cause != null; cause = cause.getCause()) {
            // The first one is thrown by the pool when no connection is free in time.
            if (cause instanceof SQLTransientConnectionException
                    || cause instanceof SQLException sql && isTemporary(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isTemporary(String state) {
        // Class 08 is a lost or refused connection.
        return state != null && (state.startsWith("08") || STATES.contains(state));
    }
}
