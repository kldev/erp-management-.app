package erp.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AddressTest {

    private final Checks checks = new Checks();

    @Test
    void textsAreTrimmed() {
        assertThat(check(" Długa 1 ", " 30-001 ", " Kraków ", "PL"))
                .isEqualTo(new Address("Długa 1", "30-001", "Kraków", CountryCode.POLAND));
        assertThat(checks.failed()).isFalse();
    }

    @Test
    void everyMissingPartHasItsOwnError() {
        Address.check(checks, "address", null);

        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("address.street", "general.required"),
                        new FieldError("address.postalCode", "general.required"),
                        new FieldError("address.city", "general.required"),
                        new FieldError("address.country", "general.required"));
    }

    @Test
    void theLongestTexts() {
        check("s".repeat(200), "1".repeat(20), "c".repeat(100), "DE");
        assertThat(checks.failed()).isFalse();

        check("s".repeat(201), "1".repeat(21), "c".repeat(101), "DE");
        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("address.street", "general.too_long"),
                        new FieldError("address.postalCode", "general.too_long"),
                        new FieldError("address.city", "general.too_long"));
    }

    @ParameterizedTest
    @CsvSource({"30001, PL", "30-01, PL", "30 001, PL", "3O-001, PL", "-, PL"})
    void aPolishPostalCodeHasItsFormat(String postalCode, String country) {
        check("Długa 1", postalCode, "Kraków", country);

        assertThat(checks.errors())
                .containsExactly(new FieldError("address.postalCode", "general.invalid_format"));
    }

    @ParameterizedTest
    @CsvSource({"10115, DE", "SW1A 1AA, GB", "-, AE"})
    void aPostalCodeOfAnotherCountryHasAnyFormat(String postalCode, String country) {
        check("Main 1", postalCode, "City", country);

        assertThat(checks.failed()).isFalse();
    }

    @Test
    void anUnknownCountryIsTheOnlyError() {
        check("Main 1", "10115", "City", "XX");

        assertThat(checks.errors())
                .containsExactly(new FieldError("address.country", "general.unknown_country"));
    }

    private Address check(String street, String postalCode, String city, String country) {
        return Address.check(
                checks, "address", new Address.Input(street, postalCode, city, country));
    }
}
