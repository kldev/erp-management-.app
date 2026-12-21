package erp.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EmailTest {

    private final Checks checks = new Checks();

    @Test
    void anAddressIsTrimmed() {
        assertThat(Email.check(checks, "email", " ewa@example.com ")).isEqualTo("ewa@example.com");
        assertThat(checks.failed()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
        ", general.required",
        "ewa, general.invalid_format",
        "ewa@example, general.invalid_format",
        "e wa@example.com, general.invalid_format",
        "a@b@c.pl, general.invalid_format"
    })
    void aWrongAddressHasOneError(String email, String code) {
        Email.check(checks, "email", email);

        assertThat(checks.errors()).containsExactly(new FieldError("email", code));
    }

    @Test
    void aTooLongAddressHasOneError() {
        Email.check(checks, "email", "a".repeat(255));

        assertThat(checks.errors()).containsExactly(new FieldError("email", "general.too_long"));
    }
}
