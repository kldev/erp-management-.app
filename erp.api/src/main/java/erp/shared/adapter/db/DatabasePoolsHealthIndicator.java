package erp.shared.adapter.db;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.SQLException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;
import org.springframework.stereotype.Component;

/** Ready means that both users can reach the database, not only the main pool. */
@Component("databasePools")
class DatabasePoolsHealthIndicator extends AbstractHealthIndicator {

    private static final int TIMEOUT_SECONDS = 2;

    private final HikariDataSource read;
    private final HikariDataSource write;

    DatabasePoolsHealthIndicator(
            HikariDataSource read, @Qualifier("writeDataSource") HikariDataSource write) {
        super("Database pools check failed");
        this.read = read;
        this.write = write;
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) throws SQLException {
        for (var pool : new HikariDataSource[] {read, write}) {
            try (var connection = pool.getConnection()) {
                if (!connection.isValid(TIMEOUT_SECONDS)) {
                    builder.down().withDetail("pool", pool.getPoolName());
                    return;
                }
            }
        }
        builder.up();
    }
}
