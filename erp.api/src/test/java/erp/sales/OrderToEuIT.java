package erp.sales;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.node.ObjectNode;

/** Nobody listens at the address of VIES in these tests, so orders cannot depend on it. */
class OrderToEuIT extends OrdersSupport {

    @Test
    void aCompanyGetsItsGoodsInAnotherEuCountry() throws Exception {
        customer = CustomerRows.addCompany("Bürobedarf Nord", "DE", "000000071");

        var order = json(create(to("DE", "10115", "Berlin")));

        var shown = json(call(key, "GET", path(order)));
        assertThat(shown.at("/deliveryAddress/country").asString()).isEqualTo("DE");
        assertThat(shown.at("/deliveryAddress/city").asString()).isEqualTo("Berlin");
        assertThat(shown.at("/netTotal/amount").asString()).isEqualTo("1299.90");
        assertThat(stockOfProduct(lamp)).isEqualTo(90);
        assertThat(move(order, "ship", 1).statusCode()).isEqualTo(200);
    }

    /** Where the company comes from does not matter, also when it is Polish. */
    @ParameterizedTest
    @ValueSource(strings = {"BE", "FR", "GR"})
    void theCountryMayBeOtherThanTheOneOfTheCustomer(String country) throws Exception {
        assertThat(create(to(country, "1000", "City")).statusCode()).isEqualTo(201);
    }

    @Test
    void aPersonGetsTheGoodsOnlyInPoland() throws Exception {
        customer = CustomerRows.addPerson("Emma Peeters");

        assertInvalid(
                create(to("BE", "1000", "Bruksela")),
                "deliveryAddress.country tax.country_not_supported");
        assertNothingHappened();

        assertThat(create(to("PL", "31-147", "Kraków")).statusCode()).isEqualTo(201);
        assertThat(create(to("BE", "1000", "Bruksela").put("pickup", true)).statusCode())
                .isEqualTo(201);
    }

    @ParameterizedTest
    @ValueSource(strings = {"CH", "GB"})
    void nobodyGetsTheGoodsOutsideTheEu(String country) throws Exception {
        assertInvalid(
                create(to(country, "8001", "City")),
                "deliveryAddress.country tax.country_not_supported");
        assertNothingHappened();
    }

    /** The answer to a repeated request does not depend on what the customer is now. */
    @Test
    void aRepeatedRequestGivesTheSameOrder() throws Exception {
        var requestKey = newKey();
        var body = to("DE", "10115", "Berlin").toString();
        var first = create(requestKey, body);
        assertThat(first.statusCode()).isEqualTo(201);
        makePerson(customer);

        var second = create(requestKey, body);

        assertThat(second.statusCode()).isEqualTo(201);
        assertThat(json(second)).isEqualTo(json(first));
        assertThat(stockOfProduct(lamp)).isEqualTo(90);
    }

    private ObjectNode to(String country, String postalCode, String city) {
        var order = order(line(lamp, 10, null));
        ((ObjectNode) order.get("deliveryAddress"))
                .put("street", "Hafenstraße 12")
                .put("postalCode", postalCode)
                .put("city", city)
                .put("country", country);
        return order;
    }

    private void assertNothingHappened() {
        assertThat(rows("select number from app.orders")).isEmpty();
        assertThat(stockOfProduct(lamp)).isEqualTo(100);
    }

    /** As when somebody corrects a kind chosen by mistake. */
    private static void makePerson(UUID customer) {
        ADMIN.sql(
                        "update app.customers set kind = 'person', tax_country = null,"
                                + " tax_number = null, version = version + 1 where id = ?")
                .param(customer)
                .update();
    }
}
