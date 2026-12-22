package erp.purchasing;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.Concurrently;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;

class SupplierRacesIT extends SuppliersSupport {

    private String adam;

    @BeforeEach
    void secondBuyer() throws Exception {
        addAccount("adam@example.com", "purchasing");
        adam = signIn("adam@example.com");
    }

    @RepeatedTest(5)
    void twoPeopleAddTheSameSupplier() throws Exception {
        var plain = supplier("Światło", "PL", "1234563218").toString();
        var spelled = supplier("Światło", "PL", "PL 123-456-32-18").toString();

        assertOneWins(
                () -> call(key, "POST", SUPPLIERS, spelled),
                () -> call(adam, "POST", SUPPLIERS, plain),
                201,
                "supplier.tax_number_taken");
        assertThat(json(call(key, "GET", SUPPLIERS)).get("items").size()).isEqualTo(1);
    }

    @RepeatedTest(5)
    void twoSuppliersTakeTheSameTaxNumber() throws Exception {
        var first = path(created(supplier("A", "DE", "111111111"))) + "/details";
        var second = path(created(supplier("B", "DE", "222222222"))) + "/details";
        var body = light().put("version", 1).toString();

        assertOneWins(
                () -> call(key, "PUT", first, body),
                () -> call(adam, "PUT", second, body),
                200,
                "supplier.tax_number_taken");
    }

    /** The version belongs to the whole supplier, so also different parts do not mix. */
    @RepeatedTest(5)
    void twoPeopleChangeDifferentPartsFromTheSameVersion() throws Exception {
        var path = path(created(light()));

        assertOneWins(
                () ->
                        call(
                                key,
                                "PUT",
                                path + "/email",
                                "{\"version\":1,\"email\":\"nowy@example.com\"}"),
                () -> call(adam, "PUT", path + "/phone", "{\"version\":1,\"phone\":\"12 345\"}"),
                200,
                "general.stale_version");
        assertThat(json(call(key, "GET", path)).get("version").asLong()).isEqualTo(2);
    }

    private static void assertOneWins(
            Callable<HttpResponse<String>> first,
            Callable<HttpResponse<String>> second,
            int success,
            String refusal)
            throws Exception {
        var responses = Concurrently.run(List.of(first, second));

        assertThat(responses)
                .extracting(HttpResponse::statusCode)
                .containsExactlyInAnyOrder(success, 409);
        assertThat(responses)
                .filteredOn(response -> response.statusCode() == 409)
                .allSatisfy(response -> assertRefused(response, 409, refusal));
    }
}
