package erp.shared.adapter.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DatabaseUnavailableTest {

    @ParameterizedTest
    @ValueSource(strings = {"40P01", "55P03", "57014", "53300", "08001", "08006"})
    void temporaryStates(String state) {
        assertThat(DatabaseUnavailable.isCauseOf(wrapped(new SQLException("x", state)))).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ER001", "23505", "42501"})
    void otherStates(String state) {
        assertThat(DatabaseUnavailable.isCauseOf(wrapped(new SQLException("x", state)))).isFalse();
    }

    @Test
    void noFreeConnectionAndErrorsWithoutAState() {
        assertThat(DatabaseUnavailable.isCauseOf(new SQLTransientConnectionException("x")))
                .isTrue();
        assertThat(DatabaseUnavailable.isCauseOf(new SQLException("x"))).isFalse();
        assertThat(DatabaseUnavailable.isCauseOf(new IllegalStateException("x"))).isFalse();
    }

    private static Exception wrapped(SQLException e) {
        return new RuntimeException(new RuntimeException(e));
    }
}
