package erp.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MoneyTest {

    private static final BigDecimal MAX = new BigDecimal("9999999.99");

    private final Checks checks = new Checks();

    @ParameterizedTest
    @CsvSource({
        "129.99, 129.99",
        "10, 10.00",
        "10.0, 10.00",
        "007, 7.00",
        "0, 0.00",
        "-0, 0.00",
        "9999999.99, 9999999.99"
    })
    void anAmountHasTwoDecimalPlaces(String text, String amount) {
        var money = check(text, "PLN");

        assertThat(checks.failed()).isFalse();
        assertThat(money).isEqualTo(new Money(new BigDecimal(amount), Currency.PLN));
        assertThat(money.amount()).hasToString(amount);
    }

    @ParameterizedTest
    @CsvSource({
        ", PLN, general.required",
        "' ', PLN, general.required",
        "1, , general.required",
        ", , general.required",
        "abc, PLN, general.invalid_format",
        "1e3, PLN, general.invalid_format",
        "'1,50', PLN, general.invalid_format",
        "' 1', PLN, general.invalid_format",
        "1., PLN, general.invalid_format",
        "+1, PLN, general.invalid_format",
        "-0.01, PLN, general.out_of_range",
        "129.990, PLN, general.out_of_range",
        "10000000, PLN, general.out_of_range",
        "11111111111111111111111111111111111111111, PLN, general.out_of_range",
        "1, EUR, general.currency_not_supported",
        "1, pln, general.currency_not_supported"
    })
    void aWrongAmountHasOneError(String amount, String currency, String code) {
        check(amount, currency);

        assertThat(checks.errors()).containsExactly(new FieldError("price", code));
    }

    @Test
    void aMissingObjectIsRequired() {
        Money.check(checks, "price", null, Currency.PLN, MAX);

        assertThat(checks.errors()).containsExactly(new FieldError("price", "general.required"));
    }

    @Test
    void theAmountAndTheCurrencyAreCheckedTogether() {
        check("abc", "EUR");

        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("price", "general.invalid_format"),
                        new FieldError("price", "general.currency_not_supported"));
    }

    @Test
    void onlyTheCurrencyOfTheDocumentIsAllowed() {
        var input = new Money.Input("30.00", "EUR");

        assertThat(Money.check(checks, "price", input, Currency.EUR, MAX))
                .isEqualTo(new Money(new BigDecimal("30.00"), Currency.EUR));
        Money.check(checks, "other", new Money.Input("1", "PLN"), Currency.EUR, MAX);
        assertThat(checks.errors())
                .containsExactly(new FieldError("other", "general.currency_not_supported"));
    }

    @Test
    void aSumKeepsTheCurrencyAndNeverMixesTwo() {
        var euro = new Money(new BigDecimal("1.10"), Currency.EUR);

        assertThat(Money.sum(Stream.of(euro, euro)))
                .isEqualTo(new Money(new BigDecimal("2.20"), Currency.EUR));
        assertThatThrownBy(() -> Money.sum(Stream.of(euro, pln("1.10"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void neverRoundsSilently() {
        var tooPrecise = new BigDecimal("0.001");

        assertThatThrownBy(() -> new Money(tooPrecise, Currency.PLN))
                .isInstanceOf(ArithmeticException.class);
    }

    @ParameterizedTest
    @CsvSource({"10.00, 0.1005, 1.01", "10.00, 0.1004, 1.00", "0.01, 0.5, 0.01", "3.33, 3, 9.99"})
    void aProductIsRoundedWithHalvesUp(String amount, BigDecimal factor, String expected) {
        assertThat(pln(amount).times(factor)).isEqualTo(pln(expected));
    }

    @Test
    void amountsAdd() {
        assertThat(Money.zero(Currency.PLN).plus(pln("0.10")).plus(pln("0.20")))
                .isEqualTo(pln("0.30"));
    }

    @Test
    void aDifferenceKeepsTheCurrencyAndMayBeBelowZero() {
        assertThat(pln("0.30").minus(pln("0.10"))).isEqualTo(pln("0.20"));
        assertThat(pln("0.10").minus(pln("0.30"))).isEqualTo(pln("-0.20"));
        var euro = Money.zero(Currency.EUR);
        assertThatThrownBy(() -> pln("0.10").minus(euro))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Money pln(String amount) {
        return new Money(new BigDecimal(amount), Currency.PLN);
    }

    private Money check(String amount, String currency) {
        return Money.check(checks, "price", new Money.Input(amount, currency), Currency.PLN, MAX);
    }
}
