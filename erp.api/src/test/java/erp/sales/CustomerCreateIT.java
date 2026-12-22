package erp.sales;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CustomerCreateIT extends CustomersSupport {

    @Test
    void createsAnActiveCompany() throws Exception {
        var response = call(key, "POST", "/api/customers", company().toString());

        assertThat(response.statusCode()).isEqualTo(201);
        var id = json(response).get("id").asString();
        assertThat(json(response).get("version").asLong()).isEqualTo(1);
        assertThat(response.headers().firstValue("Location")).contains("/api/customers/" + id);
        assertThat(call(key, "GET", "/api/customers/" + id).body())
                .isEqualTo(
                        """
                        {"id":"%s","kind":"company","name":"Biuro Plus",\
                        "taxNumber":{"country":"PL","number":"1234563218"},\
                        "email":"biuro@example.com","phone":"+48 123 456 789",\
                        "address":{"street":"Długa 1","postalCode":"30-001","city":"Kraków",\
                        "country":"PL"},"active":true,"version":1}\
                        """
                                .formatted(id));
        assertThat(ADMIN.sql("select created_by from app.customers").query(UUID.class).single())
                .isEqualTo(piotr);
    }

    @Test
    void createsAPersonWithoutATaxNumberAndAContact() throws Exception {
        var person = person("Jan Nowak").put("email", "").putNull("phone");

        var shown = json(call(key, "GET", path(created(person))));

        assertThat(shown.get("taxNumber").isNull()).isTrue();
        assertThat(shown.get("email").asString()).isEmpty();
        assertThat(shown.get("phone").asString()).isEmpty();
    }

    @Test
    void reportsAllErrorsAtOnce() throws Exception {
        assertInvalid(
                call(key, "POST", "/api/customers", "{}"),
                "kind general.required",
                "name general.required",
                "address.street general.required",
                "address.postalCode general.required",
                "address.city general.required",
                "address.country general.required");

        var wrong =
                company()
                        .put("version", 1)
                        .put("name", "a".repeat(201))
                        .put("email", "biuro")
                        .put("phone", "ext. 6");
        wrong.set("taxNumber", taxNumber("PL", "1234563217"));
        wrong.set("address", address("Długa 1", "30001", "Kraków", "XX"));
        var errors =
                new String[] {
                    "name general.too_long",
                    "taxNumber.number general.invalid_tax_number",
                    "email general.invalid_format",
                    "phone general.invalid_format",
                    "address.country general.unknown_country"
                };
        assertInvalid(call(key, "POST", "/api/customers", wrong.toString()), errors);
        var customer = path(created(company()));
        assertInvalid(call(key, "PUT", customer, wrong.toString()), errors);
        assertInvalid(
                call(key, "PUT", customer + "/details", wrong.toString()),
                "name general.too_long",
                "taxNumber.number general.invalid_tax_number");
        assertInvalid(
                call(key, "PUT", customer + "/details", "{}"),
                "version general.required",
                "kind general.required",
                "name general.required");
    }

    @Test
    void theTaxNumberDependsOnTheKind() throws Exception {
        var companyWithout = company().putNull("taxNumber");
        var personWith = company().put("kind", "person");

        assertInvalid(
                call(key, "POST", "/api/customers", companyWithout.toString()),
                "taxNumber.number customer.tax_number_required");
        assertInvalid(
                call(key, "POST", "/api/customers", personWith.toString()),
                "taxNumber.number customer.tax_number_not_allowed");

        var details = path(created(company())) + "/details";
        assertInvalid(
                call(key, "PUT", details, companyWithout.put("version", 1).toString()),
                "taxNumber.number customer.tax_number_required");
        assertInvalid(
                call(key, "PUT", details, personWith.put("version", 1).toString()),
                "taxNumber.number customer.tax_number_not_allowed");
        personWith.set("taxNumber", taxNumber("XX", "1"));
        assertInvalid(
                call(key, "PUT", details, personWith.put("kind", "company").toString()),
                "taxNumber.country general.unknown_country");
    }

    /** Also the number of an inactive customer stays taken, however it is typed. */
    @Test
    void aTakenTaxNumberIsRefused() throws Exception {
        var first = created(company());
        var second = created(person("Jan Nowak"));
        call(key, "POST", path(first) + "/deactivate", "{\"version\":1}");
        var same = company().put("version", 1).put("name", "Biuro Minus");
        same.set("taxNumber", taxNumber("PL", "PL 123-456-32-18"));

        assertRefused(
                call(key, "POST", "/api/customers", same.toString()),
                409,
                "customer.tax_number_taken");
        for (var operation : List.of("", "/details")) {
            assertRefused(
                    call(key, "PUT", path(second) + operation, same.toString()),
                    409,
                    "customer.tax_number_taken");
        }
    }
}
