package erp.seed;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

/** Calls of procedures inside one transaction. */
class Procedures {

    private final Connection connection;

    Procedures(Connection connection) {
        this.connection = connection;
    }

    /** From now on, until the end of the transaction, this account is the author of the changes. */
    void actAs(UUID account) throws SQLException {
        try (var statement =
                connection.prepareStatement("select set_config('erp.actor_id', ?, true)")) {
            statement.setString(1, account.toString());
            statement.execute();
        }
    }

    /** Returns the first value that comes back, or null when the procedure returns nothing. */
    Object call(String sql, Object... parameters) throws SQLException {
        try (var statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) {
                switch (parameters[i]) {
                    case String[] texts ->
                            statement.setArray(i + 1, connection.createArrayOf("text", texts));
                    case UUID[] ids ->
                            statement.setArray(i + 1, connection.createArrayOf("uuid", ids));
                    case Integer[] numbers ->
                            statement.setArray(i + 1, connection.createArrayOf("integer", numbers));
                    case null, default -> statement.setObject(i + 1, parameters[i]);
                }
            }
            if (!statement.execute()) {
                return null;
            }
            try (var row = statement.getResultSet()) {
                return row.next() ? row.getObject(1) : null;
            }
        }
    }
}
