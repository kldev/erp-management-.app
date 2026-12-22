package erp.sales;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.ApiSupport;
import erp.testing.Concurrently;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import tools.jackson.databind.JsonNode;

class CustomerRacesIT extends ApiSupport {

    private String piotr;
    private String adam;

    @BeforeEach
    void twoPeople() throws Exception {
        addAccount("piotr@example.com", "sales");
        addAccount("adam@example.com", "administrator");
        piotr = signIn("piotr@example.com");
        adam = signIn("adam@example.com");
    }

    @RepeatedTest(5)
    void twoPeopleAddTheSameCompany() throws Exception {
        var responses =
                together(
                        () -> call(piotr, "POST", "/api/customers", company("PL 123-456-32-18")),
                        () -> call(adam, "POST", "/api/customers", company("1234563218")));

        assertOneWon(responses, 201, "customer.tax_number_taken");
        assertThat(json(call(piotr, "GET", "/api/customers")).get("items").size()).isEqualTo(1);
    }

    /** The version belongs to the whole customer, so also different parts do not mix. */
    @RepeatedTest(5)
    void twoPeopleChangeDifferentPartsFromTheSameVersion() throws Exception {
        var created = call(piotr, "POST", "/api/customers", company("1234563218"));
        var path = "/api/customers/" + json(created).get("id").asString();

        var responses =
                together(
                        () ->
                                call(
                                        piotr,
                                        "PUT",
                                        path + "/email",
                                        "{\"version\":1,\"email\":\"nowy@example.com\"}"),
                        () ->
                                call(
                                        adam,
                                        "PUT",
                                        path + "/phone",
                                        "{\"version\":1,\"phone\":\"12 345\"}"));

        assertOneWon(responses, 200, "general.stale_version");
        assertThat(json(call(piotr, "GET", path)).get("version").asLong()).isEqualTo(2);
    }

    /** Two companies cannot take the same number either, when both change at once. */
    @RepeatedTest(5)
    void twoCustomersTakeTheSameTaxNumber() throws Exception {
        var first = json(call(piotr, "POST", "/api/customers", company("0001000114")));
        var second = json(call(piotr, "POST", "/api/customers", company("0001000226")));
        var body =
                """
                {"version":1,"kind":"company","name":"Biuro",
                 "taxNumber":{"country":"PL","number":"1234563218"}}\
                """;

        var responses =
                together(
                        () -> call(piotr, "PUT", details(first), body),
                        () -> call(adam, "PUT", details(second), body));

        assertOneWon(responses, 200, "customer.tax_number_taken");
    }

    @RepeatedTest(5)
    void twoPeopleChangeTheDetailsFromTheSameVersion() throws Exception {
        var created = json(call(piotr, "POST", "/api/customers", company("1234563218")));

        var responses =
                together(
                        () -> call(piotr, "PUT", details(created), person("Jan")),
                        () -> call(adam, "PUT", details(created), person("Ewa")));

        assertOneWon(responses, 200, "general.stale_version");
    }

    private static String details(JsonNode customer) {
        return "/api/customers/" + customer.get("id").asString() + "/details";
    }

    private static String person(String name) {
        return "{\"version\":1,\"kind\":\"person\",\"name\":\"%s\",\"taxNumber\":null}"
                .formatted(name);
    }

    private static String company(String taxNumber) {
        return """
        {"kind":"company","name":"Biuro Plus","taxNumber":{"country":"PL","number":"%s"},
         "email":"","phone":"","address":{"street":"Długa 1","postalCode":"30-001",
         "city":"Kraków","country":"PL"}}\
        """
                .formatted(taxNumber);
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
