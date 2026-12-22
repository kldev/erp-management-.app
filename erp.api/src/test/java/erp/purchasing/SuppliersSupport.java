package erp.purchasing;

import static org.assertj.core.api.Assertions.assertThat;

import erp.testing.ApiSupport;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import tools.jackson.databind.node.ObjectNode;

/** A buyer, and requests that create suppliers. */
abstract class SuppliersSupport extends ApiSupport {

    static final String SUPPLIERS = "/api/suppliers";

    UUID jan;
    String key;

    @BeforeEach
    void buyer() throws Exception {
        jan = addAccount("jan@example.com", "purchasing");
        key = signIn("jan@example.com");
    }

    static ObjectNode supplier(String name, String taxCountry, String taxNumber) {
        var body =
                JSON.createObjectNode()
                        .put("name", name)
                        .put("email", "biuro@example.com")
                        .put("phone", "+48 123 456 789");
        body.set("taxNumber", taxNumber(taxCountry, taxNumber));
        body.set("address", address("Jasna 5", "40-001", "Katowice", "PL"));
        return body;
    }

    static ObjectNode light() {
        return supplier("Światło", "PL", "123-456-32-18");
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
        var response = call(key, "POST", SUPPLIERS, body.toString());
        assertThat(response.statusCode()).isEqualTo(201);
        return UUID.fromString(json(response).get("id").asString());
    }

    static String path(UUID id) {
        return SUPPLIERS + "/" + id;
    }
}
