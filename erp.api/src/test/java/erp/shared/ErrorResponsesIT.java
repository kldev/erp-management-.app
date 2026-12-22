package erp.shared;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.DatabaseSupport;
import java.net.http.HttpResponse;
import java.sql.DriverManager;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

class ErrorResponsesIT extends DatabaseSupport {

    @Test
    void successAndRepetition() throws Exception {
        var id = addDocument("D-1", "draft");

        assertThat(approve(id, 1).body()).isEqualTo("{\"version\":2}");
        var repeated = approve(id, 1);

        assertThat(repeated.statusCode()).isEqualTo(200);
        assertThat(repeated.body()).isEqualTo("{\"version\":2}");
    }

    @Test
    void refusalFromTheDomain() throws Exception {
        assertRefused(approve(addDocument("D-1", "cancelled"), 1), 409, "probe.not_draft");
    }

    @Test
    void refusalFromAProcedure() throws Exception {
        addStock("chair", 1);

        assertRefused(approve(addDocument("D-1", "draft"), 7), 409, "general.stale_version");
        assertRefused(issue("chair", 2), 409, "probe.not_enough");
    }

    @Test
    void refusalFromANamedConstraint() throws Exception {
        addDocument("D-1", "draft");
        var id = addDocument("D-2", "draft");

        var response =
                post("/probe/documents/" + id + "/rename", "{\"version\":1,\"number\":\"D-1\"}");

        assertRefused(response, 409, "probe.number_taken");
    }

    @Test
    void unknownDocumentAndUnknownAddress() throws Exception {
        assertRefused(approve(UUID.randomUUID(), 1), 404, "general.not_found");
        assertRefused(get("/nothing"), 404, "general.not_found");
    }

    @Test
    void allInvalidFieldsAtOnce() throws Exception {
        var response =
                post(
                        "/probe/stock/issue",
                        "{\"lines\":[{\"product\":\"chair\",\"quantity\":0},{\"product\":\" \"}]}");

        assertRefused(response, 400, "general.invalid_data");
        assertThat(response.body())
                .contains(
                        "{\"field\":\"lines[0].quantity\",\"code\":\"general.out_of_range\"}",
                        "{\"field\":\"lines[1].product\",\"code\":\"general.required\"}",
                        "{\"field\":\"lines[1].quantity\",\"code\":\"general.required\"}");
    }

    @Test
    void valueOfAWrongType() throws Exception {
        var response =
                post(
                        "/probe/stock/issue",
                        "{\"lines\":[{\"product\":\"chair\",\"quantity\":\"many\"}]}");

        assertInvalid(response, "lines[0].quantity", "general.invalid_format");
    }

    @Test
    void invalidAddressParameters() throws Exception {
        assertInvalid(
                post("/probe/documents/abc/approve", "{\"version\":1}"),
                "id",
                "general.invalid_format");
        assertInvalid(get("/probe/documents?status=lost"), "status", "general.invalid_format");
        var response = get("/probe/documents?page=-1&size=1000");
        assertInvalid(response, "page", "general.out_of_range");
        assertInvalid(response, "size", "general.out_of_range");
    }

    @Test
    void brokenJson() throws Exception {
        assertRefused(post("/probe/stock/issue", "{broken"), 400, "general.invalid_data");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void unknownErrorShowsDetailsOnlyInTheLog(CapturedOutput log) throws Exception {
        var response = get("/probe/failure");

        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(response.body()).doesNotContain("internal detail", "IllegalState");
        assertThat(log).contains("internal detail");
    }

    @Test
    void rowLockedForTooLong() throws Exception {
        addStock("chair", 5);
        try (var connection = DriverManager.getConnection(URL, "postgres", "test")) {
            connection.setAutoCommit(false);
            connection.createStatement().execute("select from app.probe_stock for update");

            assertThat(issue("chair", 1).statusCode()).isEqualTo(503);
        }
        assertThat(issue("chair", 1).statusCode()).isEqualTo(204);
        assertThat(stockOf("chair")).isEqualTo(4);
    }

    private HttpResponse<String> approve(UUID id, long version) throws Exception {
        return post("/probe/documents/" + id + "/approve", "{\"version\":" + version + "}");
    }

    private HttpResponse<String> issue(String product, int quantity) throws Exception {
        return post(
                "/probe/stock/issue",
                "{\"lines\":[{\"product\":\"%s\",\"quantity\":%d}]}".formatted(product, quantity));
    }

    private static void assertRefused(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type"))
                .contains("application/problem+json");
        assertThat(response.body()).contains("\"status\":" + status, "\"code\":\"" + code + "\"");
    }

    private static void assertInvalid(HttpResponse<String> response, String field, String code) {
        assertRefused(response, 400, "general.invalid_data");
        assertThat(response.body())
                .contains("{\"field\":\"" + field + "\",\"code\":\"" + code + "\"}");
    }
}
