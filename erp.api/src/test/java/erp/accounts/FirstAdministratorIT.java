package erp.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.ErpApplication;
import erp.testing.ApiSupport;
import java.util.HashMap;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class FirstAdministratorIT extends ApiSupport {

    @Test
    void startCreatesAnAdministratorWhoCanWorkAtOnce() throws Exception {
        start("adam@example.com", "erp512");

        var key = signIn("adam@example.com", "erp512");
        var me = json(call(key, "GET", "/api/auth/me"));
        assertThat(me.get("roles").toString()).isEqualTo("[\"administrator\"]");
        assertThat(me.get("mustChangePassword").asBoolean()).isFalse();
        assertThat(call(key, "GET", "/api/accounts").statusCode()).isEqualTo(200);
        // Nobody else was there, so the account is its own author.
        assertThat(
                        ADMIN.sql("select distinct actor_id from audit.change_log")
                                .query(UUID.class)
                                .list())
                .containsExactly(UUID.fromString(me.get("id").asString()));
    }

    @Test
    void existingAccountMakesTheSettingsIrrelevant() {
        addAccount("ewa@example.com", "finance");

        start("adam", "");

        assertThat(accounts()).isEqualTo(1);
    }

    @Test
    void withoutSettingsItStartsWithAWarning(CapturedOutput log) {
        start("", "");

        assertThat(accounts()).isZero();
        assertThat(log).contains("There are no accounts");
    }

    @Test
    void wrongSettingsStopTheStartWithoutShowingThePassword(CapturedOutput log) {
        assertThatThrownBy(() -> start("adam@example.com", "tiny!"))
                .hasStackTraceContaining("account.weak_password");
        assertThat(accounts()).isZero();
        assertThat(log).doesNotContain("tiny!");
    }

    private static void start(String email, String password) {
        var settings = new HashMap<>(settings());
        settings.put("ERP_ADMIN_EMAIL", email);
        settings.put("ERP_ADMIN_PASSWORD", password);
        settings.put("server.port", "0");
        var arguments =
                settings.entrySet().stream()
                        .map(entry -> "--" + entry.getKey() + "=" + entry.getValue())
                        .toArray(String[]::new);
        new SpringApplicationBuilder(ErpApplication.class).run(arguments).close();
    }

    private static long accounts() {
        return ADMIN.sql("select count(*) from app.account_list").query(Long.class).single();
    }
}
