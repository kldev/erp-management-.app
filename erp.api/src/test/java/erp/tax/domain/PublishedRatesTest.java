package erp.tax.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The days are real: 11 November 2026 is a Wednesday without a table. */
class PublishedRatesTest {

    @ParameterizedTest
    @CsvSource({
        // Monday has the rate of Friday, Tuesday of Monday.
        "2026-12-21, 2026-12-18",
        "2026-12-22, 2026-12-21",
        "2026-12-19, 2026-12-18",
        "2026-12-20, 2026-12-18",
        // The holiday itself and the day after it.
        "2026-11-11, 2026-11-10",
        "2026-11-12, 2026-11-10",
        "2026-11-13, 2026-11-12"
    })
    void theLastTableBeforeTheDayCounts(LocalDate day, LocalDate published) {
        var rates =
                published(
                        "2026-12-21",
                        "2026-11-09",
                        "2026-11-10",
                        "2026-11-12",
                        "2026-11-13",
                        "2026-12-17",
                        "2026-12-18",
                        "2026-12-22");

        assertThat(rates.forDocumentsOf(day))
                .hasValueSatisfying(rate -> assertThat(rate.publishedOn()).isEqualTo(published));
    }

    @Test
    void theTableOfTheSameDayNeverCounts() {
        assertThat(published("2026-12-22", "2026-12-23").forDocumentsOf(LocalDate.of(2026, 12, 22)))
                .isEmpty();
    }

    @Test
    void anOldRateIsNotUsedInsteadOfAMissingOne() {
        var day = LocalDate.of(2026, 12, 22);

        assertThat(PublishedRates.firstDay(day)).isEqualTo("2026-12-12");
        assertThat(published("2026-12-12").forDocumentsOf(day)).isPresent();
        assertThat(published("2026-12-11").forDocumentsOf(day)).isEmpty();
        assertThat(new PublishedRates(List.of()).forDocumentsOf(day)).isEmpty();
    }

    private static PublishedRates published(String... days) {
        return new PublishedRates(
                Stream.of(days)
                        .map(day ->
                                new ExchangeRate(
                                        Currency.EUR,
                                        new BigDecimal("4.3"),
                                        day,
                                        LocalDate.parse(day)))
                        .toList());
    }
}
