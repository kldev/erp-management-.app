package erp.purchasing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class SupplierCreateIT extends SuppliersSupport {

    @Test
    void createsAnActiveSupplierWithAllData() throws Exception {
        var response = call(key, "POST", SUPPLIERS, light().toString());

        assertThat(response.statusCode()).isEqualTo(201);
        var id = json(response).get("id").asString();
        assertThat(json(response).get("version").asLong()).isEqualTo(1);
        assertThat(response.headers().firstValue("Location")).contains(SUPPLIERS + "/" + id);
        assertThat(call(key, "GET", SUPPLIERS + "/" + id).body())
                .isEqualTo(
                        """
                        {"id":"%s","name":"Światło",\
                        "taxNumber":{"country":"PL","number":"1234563218"},\
                        "email":"biuro@example.com","phone":"+48 123 456 789",\
                        "address":{"street":"Jasna 5","postalCode":"40-001","city":"Katowice",\
                        "country":"PL"},"active":true,"version":1}\
                        """
                                .formatted(id));
        assertThat(ADMIN.sql("select created_by from app.suppliers").query(UUID.class).single())
                .isEqualTo(jan);
    }

    @Test
    void aSupplierFromAnotherCountryNeedsNoContact() throws Exception {
        var german = supplier("Licht", "DE", "DE 123456789").put("email", "").putNull("phone");
        german.set("address", address("Hauptstr. 1", "10115", "Berlin", "DE"));

        var shown = json(call(key, "GET", path(created(german))));

        assertThat(shown.get("taxNumber")).isEqualTo(taxNumber("DE", "123456789"));
        assertThat(shown.get("email").asString()).isEmpty();
        assertThat(shown.get("phone").asString()).isEmpty();
    }

    @Test
    void reportsAllErrorsAtOnce() throws Exception {
        assertInvalid(
                call(key, "POST", SUPPLIERS, "{}"),
                "name general.required",
                "taxNumber.country general.required",
                "taxNumber.number general.required",
                "address.street general.required",
                "address.postalCode general.required",
                "address.city general.required",
                "address.country general.required");

        var wrong =
                supplier("a".repeat(201), "PL", "1234563217")
                        .put("email", "biuro")
                        .put("phone", "ext. 6");
        wrong.set("address", address("Jasna 5", "40001", "Katowice", "XX"));
        assertInvalid(
                call(key, "POST", SUPPLIERS, wrong.toString()),
                "name general.too_long",
                "taxNumber.number general.invalid_tax_number",
                "email general.invalid_format",
                "phone general.invalid_format",
                "address.country general.unknown_country");
    }

    /** Also the number of an inactive supplier stays taken, however it is typed. */
    @Test
    void aTakenTaxNumberIsRefused() throws Exception {
        var first = created(light());
        var second = created(supplier("Licht", "DE", "123456789"));
        call(key, "POST", path(first) + "/deactivate", "{\"version\":1}");
        var same = supplier("Inne światło", "PL", "PL 123-456-32-18").put("version", 1);

        assertRefused(
                call(key, "POST", SUPPLIERS, same.toString()), 409, "supplier.tax_number_taken");
        assertRefused(
                call(key, "PUT", path(second) + "/details", same.toString()),
                409,
                "supplier.tax_number_taken");
    }
}
