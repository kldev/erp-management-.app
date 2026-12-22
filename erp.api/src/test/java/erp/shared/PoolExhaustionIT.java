package erp.shared;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import erp.testing.DatabaseSupport;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;

class PoolExhaustionIT extends DatabaseSupport {

    @Test
    void busyWritePool() throws Exception {
        addStock("chair", 1);

        assertFailsFastAndRecovers(
                writePool,
                () ->
                        post(
                                "/probe/stock/issue",
                                "{\"lines\":[{\"product\":\"chair\",\"quantity\":1}]}"),
                204);
        assertThat(stockOf("chair")).isZero();
    }

    @Test
    void busyReadPool() throws Exception {
        assertFailsFastAndRecovers(readPool, () -> get("/probe/documents"), 200);
    }

    private static void assertFailsFastAndRecovers(
            HikariDataSource pool, Callable<HttpResponse<String>> request, int success)
            throws Exception {
        var taken = new ArrayList<Connection>();
        try {
            for (int i = 0; i < pool.getMaximumPoolSize(); i++) {
                taken.add(pool.getConnection());
            }
            var start = System.nanoTime();
            assertThat(request.call().statusCode()).isEqualTo(503);
            assertThat(Duration.ofNanos(System.nanoTime() - start))
                    .isBetween(Duration.ofMillis(2500), Duration.ofSeconds(5));
        } finally {
            for (var connection : taken) {
                close(connection);
            }
        }
        assertThat(request.call().statusCode()).isEqualTo(success);
    }

    private static void close(Connection connection) throws SQLException {
        connection.close();
    }
}
