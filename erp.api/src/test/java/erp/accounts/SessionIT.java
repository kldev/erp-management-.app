package erp.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.ApiSupport;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SessionIT extends ApiSupport {

    private UUID account;
    private String key;

    @BeforeEach
    void administrator() throws Exception {
        account = addAccount("adam@example.com", "administrator");
        key = signIn("adam@example.com");
    }

    @Test
    void withoutAValidKey() throws Exception {
        assertRefused(call(null, "GET", "/api/auth/me"), 401, "general.not_signed_in");
        assertRefused(call("unknown", "GET", "/api/auth/me"), 401, "general.not_signed_in");
        assertRefused(call("", "GET", "/api/auth/me"), 401, "general.not_signed_in");
    }

    @ParameterizedTest
    @CsvSource({
        "last_used_at, 29 minutes, 200",
        "last_used_at, 30 minutes, 401",
        "created_at,   479 minutes, 200",
        "created_at,   8 hours,    401",
    })
    void expires(String column, String age, int status) throws Exception {
        ADMIN.sql("update app.sessions set %s = now() - interval '%s'".formatted(column, age))
                .update();

        assertThat(call(key, "GET", "/api/auth/me").statusCode()).isEqualTo(status);
    }

    @Test
    void useProlongsTheSession() throws Exception {
        ADMIN.sql("update app.sessions set last_used_at = now() - interval '20 minutes'").update();
        call(key, "GET", "/api/auth/me");

        var recent =
                ADMIN.sql("select last_used_at > now() - interval '1 minute' from app.sessions")
                        .query(Boolean.class)
                        .single();

        assertThat(recent).isTrue();
    }

    @Test
    void roleTakenAwayStopsWorkingAtOnce() throws Exception {
        assertThat(call(key, "GET", "/api/accounts").statusCode()).isEqualTo(200);

        ADMIN.sql("update app.account_roles set role = 'sales' where account_id = ?")
                .param(account)
                .update();

        assertRefused(call(key, "GET", "/api/accounts"), 403, "general.not_allowed");
    }

    @Test
    void blockedAccountLosesItsSessionAtOnce() throws Exception {
        ADMIN.sql("update app.accounts set status = 'blocked' where id = ?")
                .param(account)
                .update();

        assertRefused(call(key, "GET", "/api/auth/me"), 401, "general.not_signed_in");
    }

    @Test
    void unknownAddress() throws Exception {
        assertRefused(call(null, "GET", "/api/nothing"), 401, "general.not_signed_in");
        assertRefused(call(key, "GET", "/api/nothing"), 404, "general.not_found");
        assertRefused(call(key, "GET", "/nothing"), 404, "general.not_found");
    }

    @Test
    void responsesAreNotCachedAndCannotBeFramed() throws Exception {
        var headers = call(key, "GET", "/api/auth/me").headers();

        assertThat(headers.firstValue("Cache-Control").orElseThrow()).contains("no-store");
        assertThat(headers.firstValue("X-Frame-Options")).contains("DENY");
        assertThat(headers.firstValue("X-Content-Type-Options")).contains("nosniff");
    }
}
