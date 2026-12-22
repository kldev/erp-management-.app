package erp.sales;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.application.Actor;
import erp.shared.application.Today;
import erp.shared.application.WriteSession;
import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxNumber;
import erp.tax.application.SavedVatNumberChecks;
import erp.testing.Concurrently;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class CustomerVatNumberIT extends CustomersSupport {

    private static final String NUMBER = "000000071";

    @Autowired SavedVatNumberChecks saved;
    @Autowired WriteSession writeSession;
    @Autowired Today today;

    private UUID german;

    @BeforeEach
    void germanCompany() {
        german = CustomerRows.addCompany("Bürobedarf Nord", "DE", NUMBER);
    }

    @Test
    void aSalespersonConfirmsTheNumberWithoutVies() throws Exception {
        assertThat(state(german).get("status").asString()).isEqualTo("not_checked");
        assertThat(state(german).get("checkedAt").isNull()).isTrue();

        var response = confirm(german, " Letter from the tax office ", 1);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response)).isEqualTo(state(german));
        var state = state(german);
        assertThat(state.get("status").asString()).isEqualTo("valid");
        assertThat(state.get("source").asString()).isEqualTo("manual");
        assertThat(state.get("confirmedBy").asString()).isEqualTo("piotr");
        assertThat(state.get("note").asString()).isEqualTo("Letter from the tax office");
        assertThat(state.get("checkedAt").isNull()).isFalse();
    }

    @Test
    void anAdministratorMayDoItToo() throws Exception {
        addAccount("anna@example.com", "administrator");
        key = signIn("anna@example.com");

        assertThat(confirm(german, "Phone call", 1).statusCode()).isEqualTo(200);
        assertThat(state(german).get("confirmedBy").asString()).isEqualTo("anna");
    }

    @Test
    void aRepeatedConfirmationKeepsTheFirstOne() throws Exception {
        var first = json(confirm(german, "First", 1));

        // Also with an old version.
        var second = confirm(german, "Second", 0);

        assertThat(second.statusCode()).isEqualTo(200);
        assertThat(json(second)).isEqualTo(first);
    }

    @Test
    void theResultOfViesStays() throws Exception {
        save(today.date(), true);
        var response = confirm(german, "Not needed", 1);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(state(german).get("source").asString()).isEqualTo("vies");
        assertThat(state(german).get("confirmedBy").isNull()).isTrue();
    }

    @Test
    void aNumberRefusedByViesTodayCannotBeConfirmed() throws Exception {
        save(today.date(), false);

        assertRefused(confirm(german, "But I know it", 1), 409, "tax.vat_number_invalid");
        assertThat(state(german).get("status").asString()).isEqualTo("invalid");
    }

    @Test
    void aResultOfYesterdayDoesNotCount() throws Exception {
        save(today.date().minusDays(1), false);

        assertThat(state(german).get("status").asString()).isEqualTo("not_checked");
        assertThat(confirm(german, "Checked today", 1).statusCode()).isEqualTo(200);
    }

    @Test
    void onlyANumberOfAnotherEuCountryIsChecked() throws Exception {
        for (var customer :
                List.of(
                        CustomerRows.addCompany("Biuro Plus", "PL", "1234563218"),
                        CustomerRows.addCompany("Alpen AG", "CH", "CHE123456789"),
                        CustomerRows.addPerson("Emma Peeters"))) {
            assertThat(state(customer).get("status").asString()).isEqualTo("not_needed");
            assertRefused(confirm(customer, "Letter", 1), 409, "tax.vat_number_not_needed");
        }
    }

    @Test
    void aChangedNumberNeedsItsOwnCheck() throws Exception {
        confirm(german, "Letter", 1);
        ADMIN.sql("update app.customers set tax_number = '000000088', version = 2 where id = ?")
                .param(german)
                .update();

        assertThat(state(german).get("status").asString()).isEqualTo("not_checked");
        // The person still sees the old number.
        assertRefused(confirm(german, "Letter", 1), 409, "general.stale_version");
        assertThat(state(german).get("status").asString()).isEqualTo("not_checked");
    }

    @Test
    void theReasonAndTheVersionAreRequired() throws Exception {
        assertInvalid(
                call(key, "POST", path(german) + "/confirm-vat-number", "{}"),
                "note general.required",
                "version general.required");
        assertInvalid(confirm(german, "x".repeat(201), 1), "note general.too_long");
        assertThat(confirm(german, "x".repeat(200), 1).statusCode()).isEqualTo(200);
    }

    @Test
    void anUnknownCustomer() throws Exception {
        var unknown = UUID.randomUUID();

        assertRefused(confirm(unknown, "Letter", 1), 404, "general.not_found");
        assertRefused(call(key, "GET", path(unknown) + "/vat-number"), 404, "general.not_found");
    }

    @ParameterizedTest
    @ValueSource(strings = {"finance", "warehouse", "purchasing"})
    void othersMayNotConfirm(String role) throws Exception {
        addAccount("ewa@example.com", role);
        key = signIn("ewa@example.com");

        assertRefused(confirm(german, "Letter", 1), 403, "general.not_allowed");
        var read = call(key, "GET", path(german) + "/vat-number");
        assertThat(read.statusCode()).isEqualTo(role.equals("finance") ? 200 : 403);
    }

    @Test
    void withoutASession() throws Exception {
        key = null;

        assertRefused(confirm(german, "Letter", 1), 401, "general.not_signed_in");
        assertRefused(
                call(null, "GET", path(german) + "/vat-number"), 401, "general.not_signed_in");
    }

    /** Whoever is first wins, and the person always learns the result that has been saved. */
    @Test
    void viesMayAnswerAtTheSameMoment() throws Exception {
        for (var i = 0; i < 20; i++) {
            ADMIN.sql("truncate app.vat_number_checks").update();

            var statuses =
                    Concurrently.run(
                            List.of(
                                    () -> confirm(german, "Letter", 1).statusCode(),
                                    () -> {
                                        save(today.date(), false);
                                        return 0;
                                    }));

            assertThat(statuses.getFirst())
                    .isEqualTo(state(german).get("status").asString().equals("valid") ? 200 : 409);
        }
    }

    private JsonNode state(UUID customer) throws Exception {
        var response = call(key, "GET", path(customer) + "/vat-number");
        assertThat(response.statusCode()).isEqualTo(200);
        return json(response);
    }

    private HttpResponse<String> confirm(UUID customer, String note, long version)
            throws Exception {
        var body = JSON.createObjectNode().put("note", note).put("version", version);
        return call(key, "POST", path(customer) + "/confirm-vat-number", body.toString());
    }

    /** As the job in the background does. */
    private void save(LocalDate day, boolean valid) {
        Actor.<Boolean, RuntimeException>callAs(
                Actor.SYSTEM,
                () ->
                        writeSession.execute(() -> {
                            saved.save(day, new TaxNumber(new CountryCode("DE"), NUMBER), valid);
                            return true;
                        }));
    }
}
