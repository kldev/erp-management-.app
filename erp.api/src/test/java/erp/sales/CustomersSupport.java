package erp.sales;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.ApiSupport;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.node.ObjectNode;

/** A salesperson, and requests that create customers. */
abstract class CustomersSupport extends ApiSupport {

    UUID piotr;
    String key;

    @BeforeEach
    void salesperson() throws Exception {
        piotr = addAccount("piotr@example.com", "sales");
        key = signIn("piotr@example.com");
    }

    static ObjectNode company() {
        var body = customer("company", "Biuro Plus").put("email", "biuro@example.com");
        body.set("taxNumber", taxNumber("PL", "123-456-32-18"));
        return body;
    }

    static ObjectNode person(String name) {
        return customer("person", name).put("email", "").putNull("taxNumber");
    }

    static ObjectNode customer(String kind, String name) {
        var body =
                JSON.createObjectNode()
                        .put("kind", kind)
                        .put("name", name)
                        .put("phone", "+48 123 456 789");
        body.set("address", address("Długa 1", "30-001", "Kraków", "PL"));
        return body;
    }

    static ObjectNode taxNumber(String country, String number) {
        return JSON.createObjectNode().put("country", country).put("number", number);
    }

    static ObjectNode address(String street, String postalCode, String city, String country) {
        return JSON.createObjectNode()
                .put("street", street)
                .put("postalCode", postalCode)
                .put("city", city)
                .put("country", country);
    }

    UUID created(ObjectNode body) throws Exception {
        var response = call(key, "POST", "/api/customers", body.toString());
        assertThat(response.statusCode()).isEqualTo(201);
        return UUID.fromString(json(response).get("id").asString());
    }

    static String path(UUID id) {
        return "/api/customers/" + id;
    }
}
