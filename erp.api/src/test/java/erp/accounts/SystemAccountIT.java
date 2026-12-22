package erp.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.testing.ApiSupport;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;

/** The author of changes that no person makes. It is in every database. */
class SystemAccountIT extends ApiSupport {

    private static final String EMAIL = "system@erp.invalid";
    private static final UUID SYSTEM = UUID.fromString("00000000-0000-7000-8000-000000000001");

    @Test
    void nobodyCanSignInToIt() throws Exception {
        var unknown = trySignIn("nobody@example.com", PASSWORD);

        for (var password : new String[] {PASSWORD, "null", "nobody"}) {
            var response = trySignIn(EMAIL, password);
            assertRefused(response, 401, "account.invalid_credentials");
            assertThat(response.body()).isEqualTo(unknown.body());
        }
        assertThat(
                        ADMIN.sql("select failed_sign_ins from app.accounts where id = ?")
                                .param(SYSTEM)
                                .query(Integer.class)
                                .single())
                .isZero();
    }

    @Test
    void theDatabaseDoesNotLetItHaveAPassword() {
        assertThatThrownBy(() ->
                        ADMIN.sql("update app.accounts set password_hash = 'x' where id = ?")
                                .param(SYSTEM)
                                .update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_account_password");
    }

    @Test
    void aPersonAlwaysHasAPassword() {
        var ewa = addAccount("ewa@example.com", "finance");

        assertThatThrownBy(() ->
                        ADMIN.sql("update app.accounts set password_hash = null" + " where id = ?")
                                .param(ewa)
                                .update())
                .hasMessageContaining("ck_account_password");
    }

    @Test
    void thereIsOnlyOne() {
        assertThatThrownBy(() ->
                        ADMIN.sql(
                                        "insert into app.accounts"
                                                + " (id, kind, email, name, must_change_password)"
                                                + " values (?, 'system', 'b@erp.invalid', 'B', false)")
                                .param(UUID.randomUUID())
                                .update())
                .hasMessageContaining("ux_account_system");
    }

    @Test
    void theListDoesNotShowIt() throws Exception {
        addAccount("adam@example.com", "administrator");

        var list = json(call(signIn("adam@example.com"), "GET", "/api/accounts")).get("items");

        assertThat(list.size()).isEqualTo(1);
        assertThat(list.get(0).get("email").asString()).isEqualTo("adam@example.com");
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            quoteCharacter = '`',
            textBlock =
                    """
                    GET  |                     |
                    PUT  |                     | {"version":1,"email":"a@example.com","name":"A"}
                    PUT  | /roles              | {"version":1,"roles":["administrator"]}
                    POST | /block              | {"version":1}
                    POST | /unblock            | {"version":1}
                    PUT  | /temporary-password | {"version":1,"temporaryPassword":"temporary password"}
                    """)
    void forTheApiItDoesNotExist(String method, String path, String body) throws Exception {
        addAccount("adam@example.com", "administrator");
        var key = signIn("adam@example.com");

        var address = "/api/accounts/" + SYSTEM + (path == null ? "" : path);

        assertRefused(call(key, method, address, body), 404, "general.not_found");
        assertThat(versionOf(SYSTEM)).isEqualTo(1);
    }
}
