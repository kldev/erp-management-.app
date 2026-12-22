package erp.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.ApiSupport;
import java.security.MessageDigest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SignInIT extends ApiSupport {

    private static final String EMAIL = "ewa@example.com";

    @BeforeEach
    void ewa() {
        addAccount(EMAIL, "finance");
    }

    @Test
    void opensASessionInACookie() throws Exception {
        var response = trySignIn("EWA@example.com", PASSWORD);

        assertThat(response.statusCode()).isEqualTo(204);
        assertThat(response.body()).isEmpty();
        assertThat(response.headers().firstValue("Set-Cookie").orElseThrow())
                .matches("erp\\.session=[\\w-]{43}; Path=/; Secure; HttpOnly; SameSite=Lax");
        var me = json(call(keyFrom(response), "GET", "/api/auth/me"));
        assertThat(me.get("email").asString()).isEqualTo(EMAIL);
    }

    @Test
    void databaseKeepsOnlyTheHashOfTheKey() throws Exception {
        var key = signIn(EMAIL);

        var stored = ADMIN.sql("select key_hash from app.sessions").query(byte[].class).single();

        assertThat(stored).isEqualTo(MessageDigest.getInstance("SHA-256").digest(key.getBytes()));
    }

    @Test
    void allReasonsOfARefusalLookTheSame() throws Exception {
        var blocked = addAccount("blocked@example.com", "sales");
        ADMIN.sql("update app.accounts set status = 'blocked' where id = ?")
                .param(blocked)
                .update();
        var locked = addAccount("locked@example.com", "sales");
        ADMIN.sql(
                        "update app.accounts set sign_in_locked_until = now() + interval '1 minute'"
                                + " where id = ?")
                .param(locked)
                .update();

        var wrong = trySignIn(EMAIL, "wrong password");
        assertRefused(wrong, 401, "account.invalid_credentials");
        for (var email :
                new String[] {"nobody@example.com", "blocked@example.com", "locked@example.com"}) {
            var response = trySignIn(email, PASSWORD);
            assertThat(response.statusCode()).isEqualTo(401);
            assertThat(response.body()).isEqualTo(wrong.body());
            assertThat(response.headers().firstValue("Set-Cookie")).isEmpty();
        }
    }

    @Test
    void missingData() throws Exception {
        assertInvalid(
                call(null, "POST", "/api/auth/sign-in", "{}"),
                "email general.required",
                "password general.required");
    }

    @Test
    void fifthWrongPasswordSuspendsSigningIn() throws Exception {
        for (int i = 0; i < 4; i++) {
            trySignIn(EMAIL, "wrong password");
        }
        assertThat(trySignIn(EMAIL, PASSWORD).statusCode()).isEqualTo(204);

        // Success starts counting again.
        for (int i = 0; i < 5; i++) {
            trySignIn(EMAIL, "wrong password");
        }
        assertRefused(trySignIn(EMAIL, PASSWORD), 401, "account.invalid_credentials");

        ADMIN.sql(
                        "update app.accounts set sign_in_locked_until = sign_in_locked_until - interval '14 minutes'")
                .update();
        assertThat(trySignIn(EMAIL, PASSWORD).statusCode()).isEqualTo(401);
        ADMIN.sql(
                        "update app.accounts set sign_in_locked_until = sign_in_locked_until - interval '1 minute'")
                .update();
        assertThat(trySignIn(EMAIL, PASSWORD).statusCode()).isEqualTo(204);
    }

    @Test
    void signingOutEndsTheSession() throws Exception {
        var key = signIn(EMAIL);
        var other = signIn(EMAIL);

        var response = call(key, "POST", "/api/auth/sign-out");

        assertThat(response.statusCode()).isEqualTo(204);
        assertThat(response.headers().firstValue("Set-Cookie").orElseThrow())
                .startsWith("erp.session=;")
                .contains("Max-Age=0");
        assertRefused(call(key, "GET", "/api/auth/me"), 401, "general.not_signed_in");
        assertRefused(call(key, "POST", "/api/auth/sign-out"), 401, "general.not_signed_in");
        assertThat(call(other, "GET", "/api/auth/me").statusCode()).isEqualTo(200);
    }

    @Test
    void foreignPageCannotSignAnybodyIn() throws Exception {
        var body = "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(EMAIL, PASSWORD);

        var response =
                send(
                        request("POST", "/api/auth/sign-in", body)
                                .header("Sec-Fetch-Site", "cross-site"));

        assertRefused(response, 403, "general.foreign_origin");
    }
}
