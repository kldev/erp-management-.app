package erp.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TaxNumberTest {

    private final Checks checks = new Checks();

    @ParameterizedTest
    @CsvSource({
        "AT, U12345678",
        "BE, 0123456789",
        "BE, 1123456789",
        "BG, 123456789",
        "BG, 1234567890",
        "CY, 12345678L",
        "CZ, 12345678",
        "CZ, 123456789",
        "CZ, 1234567890",
        "DE, 123456789",
        "DK, 12345678",
        "EE, 123456789",
        "ES, A12345678",
        "ES, 12345678A",
        "ES, X1234567R",
        "FI, 12345678",
        "FR, 12345678901",
        "FR, XX123456789",
        "GR, 123456789",
        "HR, 12345678901",
        "HU, 12345678",
        "IE, 1234567T",
        "IE, 1S12345L",
        "IE, 1+12345L",
        "IE, 1234567FA",
        "IT, 12345678901",
        "LT, 123456789",
        "LT, 123456789012",
        "LU, 12345678",
        "LV, 12345678901",
        "MT, 12345678",
        "NL, 123456789B01",
        "PL, 1234563218",
        "PT, 123456789",
        "RO, 12",
        "RO, 1234567890",
        "SE, 123456789001",
        "SI, 12345678",
        "SK, 1234567890"
    })
    void aNumberInTheFormatOfItsCountry(String country, String number) {
        assertThat(check(country, number)).isEqualTo(saved(country, number));
        assertThat(checks.failed()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
        "AT, 123456789",
        "BE, 2123456789",
        "BG, 12345678",
        "CY, 123456789",
        "CZ, 1234567",
        "DE, 12345678",
        "DK, 1234567",
        "EE, 12345678",
        "ES, 123456789",
        "FI, 1234567",
        "FR, 1234567890",
        "GR, 12345678",
        "HR, 1234567890",
        "HU, 1234567",
        "IE, 12345678",
        "IT, 1234567890",
        "LT, 1234567890",
        "LU, 1234567",
        "LV, 1234567890",
        "MT, 1234567",
        "NL, 123456789001",
        "PL, 123456321",
        "PT, 12345678",
        "RO, 1",
        "SE, 12345678901",
        "SI, 1234567",
        "SK, 123456789"
    })
    void aNumberInAnotherFormat(String country, String number) {
        check(country, number);

        assertThat(checks.errors())
                .containsExactly(new FieldError("tax.number", "general.invalid_tax_number"));
    }

    // The remainder of the last one is 10, so no digit could be right.
    @ParameterizedTest
    @ValueSource(strings = {"1234563217", "1234563281", "0000000050", "0000000030"})
    void aPolishNumberWithAWrongCheckDigit(String number) {
        check("PL", number);

        assertThat(checks.errors())
                .containsExactly(new FieldError("tax.number", "general.invalid_tax_number"));
    }

    @ParameterizedTest
    @CsvSource({
        "PL, PL 123-456-32-18, 1234563218",
        "PL, pl1234563218, 1234563218",
        "PL, 123\u00a0456\u201332\u201318, 1234563218",
        "DK, DK 12 34 56 78, 12345678",
        "BE, BE 0123.456.789, 0123456789",
        "AT, ATU12345678, U12345678",
        "NL, nl123456789b01, 123456789B01",
        "GR, EL123456789, 123456789"
    })
    void separatorsAndThePrefixAreNotSaved(String country, String typed, String number) {
        assertThat(check(country, typed)).isEqualTo(saved(country, number));
        assertThat(checks.failed()).isFalse();
    }

    @Test
    void lettersThatBelongToTheNumberStay() {
        assertThat(check("FR", "FR123456789")).isEqualTo(saved("FR", "FR123456789"));
        assertThat(check("FR", "FRFR123456789")).isEqualTo(saved("FR", "FR123456789"));
        assertThat(checks.failed()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"PL, DE123456789", "PL, PLPL1234563218", "GR, GR123456789"})
    void onlyOnePrefixOfTheSameCountry(String country, String number) {
        check(country, number);

        assertThat(checks.errors())
                .containsExactly(new FieldError("tax.number", "general.invalid_tax_number"));
    }

    @Test
    void outsideTheEuOnlyLettersAndDigitsAreChecked() {
        assertThat(check("CH", "CHE-123.456.789")).isEqualTo(saved("CH", "CHE123456789"));
        assertThat(check("US", "12")).isEqualTo(saved("US", "12"));
        assertThat(check("US", "1".repeat(20))).isEqualTo(saved("US", "1".repeat(20)));
        assertThat(checks.failed()).isFalse();

        check("US", "1");
        check("US", "1".repeat(21));
        check("US", "12/34");
        assertThat(checks.errors())
                .hasSize(3)
                .containsOnly(new FieldError("tax.number", "general.invalid_tax_number"));
    }

    /** Two letters are enough outside the EU and in no EU country. */
    @Test
    void everyEuCountryAndNoOtherHasItsOwnFormat() {
        assertThat(CountryCode.all())
                .hasSizeGreaterThan(200)
                .allSatisfy(code -> {
                    var own = new Checks();
                    TaxNumber.check(own, "tax", new TaxNumber.Input(code, "ZQ"));
                    assertThat(own.failed()).isEqualTo(new CountryCode(code).isInEu());
                });
    }

    @Test
    void theCountryAndTheNumberAreRequired() {
        TaxNumber.check(checks, "tax", null);
        check("PL", " - ");

        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("tax.country", "general.required"),
                        new FieldError("tax.number", "general.required"),
                        new FieldError("tax.number", "general.required"));
    }

    @Test
    void theNumberOfAnUnknownCountryIsNotChecked() {
        check("XX", "?");

        assertThat(checks.errors())
                .containsExactly(new FieldError("tax.country", "general.unknown_country"));
    }

    private TaxNumber check(String country, String number) {
        return TaxNumber.check(checks, "tax", new TaxNumber.Input(country, number));
    }

    private static TaxNumber saved(String country, String number) {
        return new TaxNumber(new CountryCode(country), number);
    }
}
