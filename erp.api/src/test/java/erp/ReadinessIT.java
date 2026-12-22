package erp;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.DatabaseSupport;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ReadinessIT extends DatabaseSupport {

    private static final String READINESS = "/actuator/health/readiness";

    @Test
    void readyWhenBothPoolsWork() throws Exception {
        assertThat(get(READINESS).statusCode()).isEqualTo(200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"erp_app", "erp_reader"})
    void notReadyWhenOneUserCannotConnect(String user) throws Exception {
        ADMIN.sql("alter role " + user + " nologin").update();
        try {
            ADMIN.sql("select pg_terminate_backend(pid) from pg_stat_activity where usename = ?")
                    .param(user)
                    .query()
                    .listOfRows();

            assertThat(get(READINESS).statusCode()).isEqualTo(503);
            assertThat(get("/actuator/health/liveness").statusCode()).isEqualTo(200);
        } finally {
            ADMIN.sql("alter role " + user + " login").update();
        }
        assertReadyAgain();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator", "/actuator/env", "/actuator/metrics", "/actuator/beans"})
    void otherEndpointsAreHidden(String path) throws Exception {
        assertThat(get(path).statusCode()).isEqualTo(404);
    }

    private void assertReadyAgain() throws Exception {
        var deadline = Instant.now().plus(Duration.ofSeconds(15));
        while (get(READINESS).statusCode() != 200) {
            assertThat(Instant.now()).isBefore(deadline);
            Thread.sleep(100);
        }
    }
}
