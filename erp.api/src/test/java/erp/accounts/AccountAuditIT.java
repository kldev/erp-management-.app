package erp.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.ApiSupport;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

class AccountAuditIT extends ApiSupport {

    record Change(String tableName, String operation, String changes) {}

    @Test
    void everyChangeHasItsEntryWithThePerson() throws Exception {
        var adam = addAccount("adam@example.com", "administrator");
        var key = signIn("adam@example.com");
        ADMIN.sql("truncate audit.change_log").update();

        var id =
                UUID.fromString(
                        json(call(
                                        key,
                                        "POST",
                                        "/api/accounts",
                                        """
                                        {"email":"ewa@example.com","name":"Ewa","roles":["finance"],
                                         "temporaryPassword":"temporary password"}\
                                        """))
                                .get("id")
                                .asString());
        var path = "/api/accounts/" + id;
        call(key, "PUT", path, "{\"version\":1,\"email\":\"ewa@example.com\",\"name\":\"Ewa N\"}");
        call(key, "PUT", path + "/roles", "{\"version\":2,\"roles\":[\"sales\"]}");
        call(key, "POST", path + "/block", "{\"version\":3}");

        var changes = changesOf(id);
        assertThat(changes.subList(0, 2))
                .extracting(Change::tableName, Change::operation)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("accounts", "insert"),
                        org.assertj.core.groups.Tuple.tuple("account_roles", "insert"));
        assertThat(changes.getFirst().changes()).contains("ewa@example.com", "password_changed_at");
        assertThat(changes.subList(2, changes.size()))
                .containsExactly(
                        new Change(
                                "accounts",
                                "update",
                                "{\"name\": {\"new\": \"Ewa N\", \"old\": \"Ewa\"}}"),
                        new Change(
                                "account_roles",
                                "delete",
                                "{\"role\": {\"new\": null, \"old\": \"finance\"}}"),
                        new Change(
                                "account_roles",
                                "insert",
                                "{\"role\": {\"new\": \"sales\", \"old\": null}}"),
                        new Change(
                                "accounts",
                                "update",
                                "{\"status\": {\"new\": \"blocked\", \"old\": \"active\"}}"));
        assertThat(
                        ADMIN.sql("select distinct actor_id from audit.change_log")
                                .query(UUID.class)
                                .list())
                .containsExactly(adam);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void secretsAppearNowhere(CapturedOutput log) throws Exception {
        addAccount("adam@example.com", "administrator");
        var ewa = addAccount("ewa@example.com", "finance");
        var key = signIn("adam@example.com");
        var responses =
                List.of(
                        trySignIn("ewa@example.com", "wrong password 1"),
                        call(
                                key,
                                "PUT",
                                "/api/accounts/" + ewa + "/temporary-password",
                                "{\"version\":1,\"temporaryPassword\":\"temporary password\"}"),
                        call(
                                key,
                                "PUT",
                                "/api/auth/password",
                                "{\"currentPassword\":\"%s\",\"newPassword\":\"another long password\"}"
                                        .formatted(PASSWORD)),
                        call(key, "GET", "/api/accounts"),
                        call(key, "GET", "/api/accounts/" + ewa),
                        call(key, "GET", "/api/auth/me"));

        var everything = new StringBuilder(log.getAll());
        responses.forEach(response -> everything.append(response.body()));
        everything.append(
                ADMIN.sql(
                                "select coalesce(string_agg(changes::text, ' '), '') from audit.change_log")
                        .query(String.class)
                        .single());

        assertThat(everything)
                .contains("Sign-in refused", "password_changed_at")
                .doesNotContain(
                        "$2a$",
                        key,
                        PASSWORD,
                        "wrong password 1",
                        "temporary password",
                        "another long password");
    }

    private static List<Change> changesOf(UUID id) {
        return ADMIN.sql(
                        "select table_name, operation, changes::text from audit.change_log"
                                + " where row_id = ? order by id")
                .param(id)
                .query(Change.class)
                .list();
    }
}
