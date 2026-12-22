package erp.testing;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Accounts prepared directly in the database and a simple browser. */
public abstract class ApiSupport extends DatabaseSupport {

    public static final String PASSWORD = "correct horse battery";
    public static final JsonMapper JSON = JsonMapper.shared();

    private static final String PASSWORD_HASH = new BCryptPasswordEncoder(4).encode(PASSWORD);
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    public static UUID addAccount(String email, String... roles) {
        var id = UUID.randomUUID();
        ADMIN.sql(
                        "insert into app.accounts (id, email, name, password_hash, must_change_password)"
                                + " values (?, ?, ?, ?, false)")
                .params(id, email, email.substring(0, email.indexOf('@')), PASSWORD_HASH)
                .update();
        for (var role : roles) {
            ADMIN.sql("insert into app.account_roles values (?, ?)").params(id, role).update();
        }
        return id;
    }

    public static void requirePasswordChange(UUID id) {
        ADMIN.sql("update app.accounts set must_change_password = true where id = ?")
                .param(id)
                .update();
    }

    public static long versionOf(UUID id) {
        return ADMIN.sql("select version from app.accounts where id = ?")
                .param(id)
                .query(Long.class)
                .single();
    }

    /** Signs in and returns the key of the session. */
    protected String signIn(String email) throws IOException, InterruptedException {
        return signIn(email, PASSWORD);
    }

    protected String signIn(String email, String password)
            throws IOException, InterruptedException {
        var response = trySignIn(email, password);
        assertThat(response.statusCode()).isEqualTo(204);
        return keyFrom(response);
    }

    protected HttpResponse<String> trySignIn(String email, String password)
            throws IOException, InterruptedException {
        return call(
                null,
                "POST",
                "/api/auth/sign-in",
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password));
    }

    public static String keyFrom(HttpResponse<String> response) {
        var cookie = response.headers().firstValue("Set-Cookie").orElseThrow();
        return cookie.substring("erp.session=".length(), cookie.indexOf(';'));
    }

    protected HttpResponse<String> call(String key, String method, String path)
            throws IOException, InterruptedException {
        return call(key, method, path, null);
    }

    /** A null key means no session. */
    protected HttpResponse<String> call(String key, String method, String path, String body)
            throws IOException, InterruptedException {
        var request = request(method, path, body).header("Sec-Fetch-Site", "same-origin");
        if (key != null) {
            request.header("Cookie", "erp.session=" + key);
        }
        return send(request);
    }

    protected HttpRequest.Builder request(String method, String path, String body) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json")
                .method(
                        method,
                        body == null
                                ? HttpRequest.BodyPublishers.noBody()
                                : HttpRequest.BodyPublishers.ofString(body));
    }

    public static HttpResponse<String> send(HttpRequest.Builder request)
            throws IOException, InterruptedException {
        return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    public static JsonNode json(HttpResponse<String> response) {
        return JSON.readTree(response.body());
    }

    public static void assertRefused(HttpResponse<String> response, int status, String code) {
        assertThat(response.body()).contains("\"code\":\"" + code + "\"");
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type"))
                .contains("application/problem+json");
    }

    /** Pairs "field code", all of them. */
    public static void assertInvalid(HttpResponse<String> response, String... errors) {
        assertRefused(response, 400, "general.invalid_data");
        var found =
                json(response)
                        .get("errors")
                        .valueStream()
                        .map(e -> e.get("field").asString() + " " + e.get("code").asString())
                        .toList();
        assertThat(found).containsExactlyInAnyOrderElementsOf(List.of(errors));
    }

    public static void assertVersion(HttpResponse<String> response, long version) {
        assertThat(response.body()).isEqualTo("{\"version\":" + version + "}");
        assertThat(response.statusCode()).isEqualTo(200);
    }
}
