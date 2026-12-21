package erp.sales.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.shared.domain.Checks;
import erp.shared.domain.FieldError;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class DiscountTest {

    private final Checks checks = new Checks();

    @ParameterizedTest
    @CsvSource({"0, 0.00", "10, 10.00", "12.5, 12.50", "0.01, 0.01", "100, 100.00", "100.00, 100"})
    void aDiscountHasTwoDecimalPlaces(String text, String percent) {
        assertThat(check(text)).isEqualTo(new Discount(new BigDecimal(percent)));
        assertThat(checks.failed()).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void aMissingOneMeansNoDiscount(String text) {
        assertThat(check(text)).isEqualTo(Discount.NONE);
        assertThat(checks.failed()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
        "abc, general.invalid_format",
        "'10,5', general.invalid_format",
        "10%, general.invalid_format",
        "1e1, general.invalid_format",
        "-0.01, order.invalid_discount",
        "100.01, order.invalid_discount",
        "0.001, order.invalid_discount",
        "11111111111111111111111111111111111111111, order.invalid_discount"
    })
    void aWrongDiscountHasOneError(String text, String code) {
        check(text);

        assertThat(checks.errors()).containsExactly(new FieldError("discount", code));
    }

    @Test
    void aWrongOneInTheProgramIsABug() {
        var tooMuch = new BigDecimal("100.01");

        assertThatThrownBy(() -> new Discount(tooMuch))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private Discount check(String text) {
        return Discount.check(checks, "discount", text);
    }
}
