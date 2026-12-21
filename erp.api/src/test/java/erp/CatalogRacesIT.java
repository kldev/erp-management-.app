package erp;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;

class CatalogRacesIT extends AccountsSupport {

    private String olga;
    private String adam;

    @BeforeEach
    void twoPeople() throws Exception {
        addAccount("olga@example.com", "warehouse");
        addAccount("adam@example.com", "administrator");
        olga = signIn("olga@example.com");
        adam = signIn("adam@example.com");
    }

    @RepeatedTest(5)
    void twoPeopleAddTheSameCategory() throws Exception {
        var responses =
                together(
                        () -> call(olga, "POST", "/api/categories", "{\"name\":\"Łóżka\"}"),
                        () -> call(adam, "POST", "/api/categories", "{\"name\":\"ŁÓŻKA\"}"));

        assertOneWon(responses, 201, "category.name_taken");
        assertThat(json(call(olga, "GET", "/api/categories")).size()).isEqualTo(1);
    }

    @RepeatedTest(5)
    void twoPeopleRenameTheSameCategory() throws Exception {
        var created = call(olga, "POST", "/api/categories", "{\"name\":\"Lampy\"}");
        var path = "/api/categories/" + json(created).get("id").asString();

        var responses =
                together(
                        () -> call(olga, "PUT", path, "{\"version\":1,\"name\":\"Lampki\"}"),
                        () -> call(adam, "PUT", path, "{\"version\":1,\"name\":\"Światło\"}"));

        assertOneWon(responses, 200, "general.stale_version");
    }

    private static List<HttpResponse<String>> together(
            Callable<HttpResponse<String>> first, Callable<HttpResponse<String>> second)
            throws Exception {
        return Concurrently.run(List.of(first, second));
    }

    private static void assertOneWon(
            List<HttpResponse<String>> responses, int success, String refusal) {
        assertThat(responses)
                .extracting(HttpResponse::statusCode)
                .containsExactlyInAnyOrder(success, 409);
        assertThat(responses)
                .filteredOn(response -> response.statusCode() == 409)
                .allSatisfy(response -> assertRefused(response, 409, refusal));
    }
}
