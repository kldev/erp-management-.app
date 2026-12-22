package erp.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ExchangeRateTest {

    @ParameterizedTest
    @CsvSource({
        "3000.00, 4.3, 12900.00",
        "2325.58, 4.3, 9999.99",
        "2325.59, 4.3, 10000.04",
        "187.73, 4.3, 807.24",
        // Exactly half a grosz.
        "0.10, 4.35, 0.44",
        "0.10, 4.3499, 0.43",
        "0, 4.3, 0.00"
    })
    void euroBecomesPln(String euro, String rate, String pln) {
        assertThat(rate(rate).toPln(money(euro, Currency.EUR))).isEqualTo(money(pln, Currency.PLN));
    }

    @ParameterizedTest
    @CsvSource({
        "129.99, 4.3, 30.23",
        "80.00, 4.3, 18.60",
        // Exactly half a cent.
        "0.02, 4, 0.01",
        "0.02, 4.0001, 0.00",
        "0, 4.3, 0.00"
    })
    void plnBecomesEuro(String pln, String rate, String euro) {
        assertThat(rate(rate).fromPln(money(pln, Currency.PLN)))
                .isEqualTo(money(euro, Currency.EUR));
    }

    @Test
    void theOtherCurrencyIsABug() {
        var rate = rate("4.3");

        assertThatThrownBy(() -> rate.toPln(money("1", Currency.PLN)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> rate.fromPln(money("1", Currency.EUR)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aRateHasFourDecimalPlaces() {
        assertThat(rate("4.447").rate()).hasToString("4.4470");
        assertThatThrownBy(() -> rate("4.44705")).isInstanceOf(ArithmeticException.class);
    }

    @ParameterizedTest
    @CsvSource({
        "PLN, 1, 1/A/NBP/2026",
        "EUR, 0, 1/A/NBP/2026",
        "EUR, -4.3, 1/A/NBP/2026",
        "EUR, 4.3, ' '"
    })
    void aWrongRateCannotExist(Currency currency, BigDecimal rate, String table) {
        var day = LocalDate.of(2026, 12, 18);

        assertThatThrownBy(() -> new ExchangeRate(currency, rate, table, day))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static ExchangeRate rate(String rate) {
        return new ExchangeRate(
                Currency.EUR, new BigDecimal(rate), "246/A/NBP/2026", LocalDate.of(2026, 12, 18));
    }

    private static Money money(String amount, Currency currency) {
        return new Money(new BigDecimal(amount), currency);
    }
}
