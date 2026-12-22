package erp.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CountryCodeTest {

    private final Checks checks = new Checks();

    @ParameterizedTest
    @ValueSource(strings = {"PL", "DE", "BE", "GR", "US"})
    void aKnownCountry(String code) {
        assertThat(CountryCode.check(checks, "country", code)).contains(new CountryCode(code));
        assertThat(checks.failed()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
        ", general.required",
        "' ', general.required",
        "XX, general.unknown_country",
        "EL, general.unknown_country",
        "pl, general.unknown_country",
        "POL, general.unknown_country"
    })
    void aWrongCountryHasOneError(String code, String error) {
        assertThat(CountryCode.check(checks, "country", code)).isEmpty();
        assertThat(checks.errors()).containsExactly(new FieldError("country", error));
    }

    @ParameterizedTest
    @CsvSource({
        "PL, true, false",
        "DE, true, true",
        "GR, true, true",
        "CH, false, false",
        "GB, false, false"
    })
    void theEuAndTheRestOfIt(String code, boolean inEu, boolean abroad) {
        assertThat(new CountryCode(code).isInEu()).isEqualTo(inEu);
        assertThat(new CountryCode(code).isInEuAbroad()).isEqualTo(abroad);
    }

    @Test
    void anUnknownCountryCannotBeCreated() {
        assertThatThrownBy(() -> new CountryCode("XX"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
