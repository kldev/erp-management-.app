package erp.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.ApiSupport;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class AccountManagementIT extends ApiSupport {

    private UUID adam;
    private UUID ewa;
    private String key;

    @BeforeEach
    void administrator() throws Exception {
        adam = addAccount("adam@example.com", "administrator");
        ewa = addAccount("ewa@example.com", "finance");
        key = signIn("adam@example.com");
    }

    @Test
    void createsAnAccountWithATemporaryPassword() throws Exception {
        var response =
                call(key, "POST", "/api/accounts", newAccount("new@example.com", "sales", "hr"));

        assertThat(response.statusCode()).isEqualTo(201);
        var id = json(response).get("id").asString();
        assertThat(json(response).get("version").asLong()).isEqualTo(1);
        assertThat(response.headers().firstValue("Location")).contains("/api/accounts/" + id);
        assertThat(call(key, "GET", "/api/accounts/" + id).body())
                .isEqualTo(
                        """
                        {"id":"%s","email":"new@example.com","name":"New","status":"active",\
                        "roles":["hr","sales"],"mustChangePassword":true,"version":1}\
                        """
                                .formatted(id));
        var newKey = signIn("new@example.com", "temporary password");
        assertRefused(
                call(newKey, "GET", "/api/accounts"), 403, "account.password_change_required");
    }

    @Test
    void repeatedCreationIsRefusedByTheEmail() throws Exception {
        assertRefused(
                call(key, "POST", "/api/accounts", newAccount("EWA@example.com", "sales")),
                409,
                "account.email_taken");
        assertThat(ADMIN.sql("select count(*) from app.account_list").query(Long.class).single())
                .isEqualTo(2);
    }

    @Test
    void creationReportsAllErrorsAtOnce() throws Exception {
        assertInvalid(
                call(key, "POST", "/api/accounts", "{}"),
                "email general.required",
                "name general.required",
                "roles account.role_required",
                "temporaryPassword general.required");
        assertInvalid(
                call(
                        key,
                        "POST",
                        "/api/accounts",
                        "{\"email\":\"x\",\"name\":\"X\",\"roles\":[\"boss\"],"
                                + "\"temporaryPassword\":\"short\"}"),
                "email general.invalid_format",
                "roles[0] account.unknown_role",
                "temporaryPassword account.weak_password");
    }

    @ParameterizedTest
    @CsvSource(
            nullValues = "-",
            value = {
                "-,              'adam,ewa,ola'",
                "search=OLA,     ola",
                "search=example, 'adam,ewa,ola'",
                "search=%25,     -",
                "search=_,       -",
                "search=%5C,     -",
                "role=finance,   'ewa,ola'",
                "role=hr,        -",
                "status=blocked, ola",
                "status=active&role=finance, ewa",
            })
    void filters(String query, String names) throws Exception {
        var ola = addAccount("ola@example.com", "finance", "sales");
        ADMIN.sql("update app.accounts set status = 'blocked' where id = ?").param(ola).update();

        var response = call(key, "GET", "/api/accounts" + (query == null ? "" : "?" + query));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).get("items").valueStream().map(a -> a.get("name").asString()))
                .containsExactly(names == null ? new String[0] : names.split(","));
    }

    @Test
    void listsInPartsAndRefusesUnknownFilters() throws Exception {
        var first = json(call(key, "GET", "/api/accounts?size=1"));
        assertThat(first.get("items").size()).isEqualTo(1);
        assertThat(first.get("hasMore").asBoolean()).isTrue();
        assertThat(json(call(key, "GET", "/api/accounts?size=1&page=1")).get("hasMore").asBoolean())
                .isFalse();

        // Without limits one request could read the whole table.
        assertInvalid(
                call(key, "GET", "/api/accounts?page=-1&size=101"),
                "page general.out_of_range",
                "size general.out_of_range");
        assertInvalid(call(key, "GET", "/api/accounts?size=0"), "size general.out_of_range");
        assertInvalid(call(key, "GET", "/api/accounts?page=10001"), "page general.out_of_range");
        assertThat(call(key, "GET", "/api/accounts?size=100&page=10000").statusCode())
                .isEqualTo(200);
        assertInvalid(call(key, "GET", "/api/accounts?size=many"), "size general.invalid_format");

        assertInvalid(
                call(key, "GET", "/api/accounts?status=lost&role=boss"),
                "status general.invalid_format",
                "role account.unknown_role");
    }

    @Test
    void changesNameAndEmail() throws Exception {
        var path = "/api/accounts/" + ewa;
        var body = "{\"version\":1,\"email\":\"Ewa.Nowak@example.com\",\"name\":\"Ewa Nowak\"}";

        assertVersion(call(key, "PUT", path, body), 2);
        assertVersion(call(key, "PUT", path, body), 2);
        assertThat(call(key, "GET", path).body())
                .contains("Ewa.Nowak@example.com", "\"name\":\"Ewa Nowak\"");
        assertRefused(
                call(
                        key,
                        "PUT",
                        path,
                        "{\"version\":2,\"email\":\"adam@example.com\",\"name\":\"Ewa\"}"),
                409,
                "account.email_taken");
        assertInvalid(
                call(key, "PUT", path, "{}"),
                "version general.required",
                "email general.required",
                "name general.required");
    }

    @Test
    void changesRoles() throws Exception {
        var path = "/api/accounts/" + ewa + "/roles";

        assertVersion(call(key, "PUT", path, "{\"version\":1,\"roles\":[\"hr\",\"sales\"]}"), 2);
        // The same set in another order changes nothing, also with an old version.
        assertVersion(call(key, "PUT", path, "{\"version\":1,\"roles\":[\"sales\",\"hr\"]}"), 2);
        assertInvalid(
                call(key, "PUT", path, "{\"version\":2,\"roles\":[]}"),
                "roles account.role_required");
        assertInvalid(
                call(key, "PUT", path, "{\"roles\":[\"sales\",\"boss\"]}"),
                "version general.required",
                "roles[1] account.unknown_role");
        assertRefused(
                call(
                        key,
                        "PUT",
                        "/api/accounts/" + adam + "/roles",
                        "{\"version\":1,\"roles\":[\"sales\"]}"),
                403,
                "account.own_roles");
    }

    @Test
    void blockingEndsSessionsAndUnblockingEndsTheSuspension() throws Exception {
        var ewaKey = signIn("ewa@example.com");
        var path = "/api/accounts/" + ewa;

        assertVersion(call(key, "POST", path + "/block", "{\"version\":1}"), 2);
        assertVersion(call(key, "POST", path + "/block", "{\"version\":1}"), 2);
        assertRefused(call(ewaKey, "GET", "/api/auth/me"), 401, "general.not_signed_in");
        assertThat(openSessions(ewa)).isZero();

        suspend(ewa);
        assertVersion(call(key, "POST", path + "/unblock", "{\"version\":2}"), 3);
        assertVersion(call(key, "POST", path + "/unblock", "{\"version\":2}"), 3);
        assertThat(call(ewaKey, "GET", "/api/auth/me").statusCode()).isEqualTo(401);
        assertThat(trySignIn("ewa@example.com", PASSWORD).statusCode()).isEqualTo(204);
    }

    @Test
    void nobodyBlocksThemselves() throws Exception {
        var path = "/api/accounts/" + adam;

        assertRefused(
                call(key, "POST", path + "/block", "{\"version\":1}"), 403, "account.own_status");
        // Already active, so this changes nothing.
        assertVersion(call(key, "POST", path + "/unblock", "{\"version\":1}"), 1);
    }

    @Test
    void temporaryPasswordEndsSessionsAndTheSuspension() throws Exception {
        var ewaKey = signIn("ewa@example.com");
        suspend(ewa);
        var path = "/api/accounts/" + ewa + "/temporary-password";
        var body = "{\"version\":%d,\"temporaryPassword\":\"temporary password\"}";

        assertVersion(call(key, "PUT", path, body.formatted(1)), 2);

        assertThat(call(ewaKey, "GET", "/api/auth/me").statusCode()).isEqualTo(401);
        assertThat(trySignIn("ewa@example.com", PASSWORD).statusCode()).isEqualTo(401);
        var newKey = signIn("ewa@example.com", "temporary password");
        assertThat(json(call(newKey, "GET", "/api/auth/me")).get("mustChangePassword").asBoolean())
                .isTrue();
        // A repeated request may carry another password, so it needs the current version.
        assertRefused(call(key, "PUT", path, body.formatted(1)), 409, "general.stale_version");
        assertInvalid(
                call(key, "PUT", path, "{\"temporaryPassword\":\"short\"}"),
                "version general.required",
                "temporaryPassword account.weak_password");
        assertRefused(
                call(
                        key,
                        "PUT",
                        "/api/accounts/" + adam + "/temporary-password",
                        body.formatted(1)),
                403,
                "account.own_password");
    }

    static Stream<String[]> changes() {
        return Stream.of(
                new String[] {"PUT", "", "\"email\":\"e@example.com\",\"name\":\"E\""},
                new String[] {"PUT", "/roles", "\"roles\":[\"hr\"]"},
                new String[] {"POST", "/block", "\"x\":1"},
                new String[] {
                    "PUT", "/temporary-password", "\"temporaryPassword\":\"temporary password\""
                });
    }

    @ParameterizedTest
    @MethodSource("changes")
    void staleVersionAndUnknownAccount(String method, String path, String data) throws Exception {
        var body = "{\"version\":7," + data + "}";

        assertRefused(
                call(key, method, "/api/accounts/" + ewa + path, body),
                409,
                "general.stale_version");
        assertRefused(
                call(key, method, "/api/accounts/" + UUID.randomUUID() + path, body),
                404,
                "general.not_found");
        assertThat(versionOf(ewa)).isEqualTo(1);
    }

    @Test
    void staleVersionOfABlockedAccount() throws Exception {
        ADMIN.sql("update app.accounts set status = 'blocked' where id = ?").param(ewa).update();

        assertRefused(
                call(key, "POST", "/api/accounts/" + ewa + "/unblock", "{\"version\":7}"),
                409,
                "general.stale_version");
        assertRefused(
                call(key, "GET", "/api/accounts/" + UUID.randomUUID()), 404, "general.not_found");
    }

    private static String newAccount(String email, String... roles) {
        return """
        {"email":"%s","name":"New","roles":["%s"],"temporaryPassword":"temporary password"}\
        """
                .formatted(email, String.join("\",\"", roles));
    }

    private static void suspend(UUID id) {
        ADMIN.sql(
                        "update app.accounts set sign_in_locked_until = now() + interval '10 minutes'"
                                + " where id = ?")
                .param(id)
                .update();
    }

    private static long openSessions(UUID id) {
        return ADMIN.sql(
                        "select count(*) from app.sessions where account_id = ? and ended_at is null")
                .param(id)
                .query(Long.class)
                .single();
    }
}
