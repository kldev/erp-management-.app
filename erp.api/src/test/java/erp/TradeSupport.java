package erp;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.ApiSupport;
import java.net.http.HttpResponse;
import java.util.UUID;

/** Steps of people from different departments, each with an own session. */
abstract class TradeSupport extends ApiSupport {

    protected String person(String name, String role) throws Exception {
        addAccount(name + "@example.com", role);
        return signIn(name + "@example.com");
    }

    protected HttpResponse<String> create(String key, String path, String body) throws Exception {
        return send(
                request("POST", path, body)
                        .header("Sec-Fetch-Site", "same-origin")
                        .header("Cookie", "erp.session=" + key)
                        .header("Idempotency-Key", UUID.randomUUID().toString()));
    }

    /** Returns the path of what was created. */
    protected String created(String key, String path, String body) throws Exception {
        var response = create(key, path, body);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return response.headers().firstValue("Location").orElseThrow();
    }

    protected HttpResponse<String> move(String key, String path, String move, long version)
            throws Exception {
        return call(key, "POST", path + "/" + move, "{\"version\":" + version + "}");
    }

    protected String amount(String key, String path, String field) throws Exception {
        return json(call(key, "GET", path)).at(field + "/amount").asString();
    }

    protected int stock(String key, UUID product) throws Exception {
        return json(call(key, "GET", "/api/products/" + product)).get("stock").asInt();
    }
}
