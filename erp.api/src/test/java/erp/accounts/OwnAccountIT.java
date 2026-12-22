package erp.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.ApiSupport;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OwnAccountIT extends ApiSupport {

    private static final String EMAIL = "ewa@example.com";
    private static final String NEW_PASSWORD = "another long password";

    private UUID ewa;
    private String key;

    @BeforeEach
    void signedIn() throws Exception {
        ewa = addAccount(EMAIL, "finance", "sales");
        key = signIn(EMAIL);
    }

    @Test
    void showsThePersonWithPermissions() throws Exception {
        var me = json(call(key, "GET", "/api/auth/me"));

        assertThat(me.get("id").asString()).isEqualTo(ewa.toString());
        assertThat(me.get("name").asString()).isEqualTo("ewa");
        assertThat(me.get("roles").valueStream().map(r -> r.asString()))
                .containsExactly("finance", "sales");
        assertThat(me.get("permissions").valueStream().map(p -> p.asString()))
                .containsExactly(
                        "catalog.read",
                        "customers.manage",
                        "customers.read",
                        "invoices.manage",
                        "invoices.read",
                        "orders.manage",
                        "orders.read",
                        "reports.read");
        assertThat(me.get("mustChangePassword").asBoolean()).isFalse();
    }

    @Test
    void changingThePasswordEndsOtherSessions() throws Exception {
        requirePasswordChange(ewa);
        var other = signIn(EMAIL);

        assertThat(change(PASSWORD, NEW_PASSWORD).statusCode()).isEqualTo(204);

        var me = call(key, "GET", "/api/auth/me");
        assertThat(me.statusCode()).isEqualTo(200);
        assertThat(json(me).get("mustChangePassword").asBoolean()).isFalse();
        assertThat(call(other, "GET", "/api/auth/me").statusCode()).isEqualTo(401);
        assertThat(trySignIn(EMAIL, PASSWORD).statusCode()).isEqualTo(401);
        assertThat(trySignIn(EMAIL, NEW_PASSWORD).statusCode()).isEqualTo(204);
        assertThat(versionOf(ewa)).isEqualTo(1);
    }

    @Test
    void repeatedChangeFailsBecauseThePasswordIsAlreadyDifferent() throws Exception {
        change(PASSWORD, NEW_PASSWORD);

        assertInvalid(
                change(PASSWORD, NEW_PASSWORD), "currentPassword account.wrong_current_password");
    }

    @Test
    void wrongData() throws Exception {
        assertInvalid(
                call(key, "PUT", "/api/auth/password", "{}"),
                "currentPassword general.required",
                "newPassword general.required");
        assertInvalid(change(PASSWORD, "short"), "newPassword account.weak_password");
        assertInvalid(change(PASSWORD, PASSWORD), "newPassword account.weak_password");
        assertInvalid(
                change("wrong password", NEW_PASSWORD),
                "currentPassword account.wrong_current_password");
    }

    @Test
    void stolenSessionCannotGuessThePassword() throws Exception {
        for (int i = 0; i < 5; i++) {
            change("wrong password", NEW_PASSWORD);
        }

        assertInvalid(
                change(PASSWORD, NEW_PASSWORD), "currentPassword account.wrong_current_password");
        assertThat(trySignIn(EMAIL, PASSWORD).statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> change(String current, String replacement) throws Exception {
        return call(
                key,
                "PUT",
                "/api/auth/password",
                "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}"
                        .formatted(current, replacement));
    }
}
