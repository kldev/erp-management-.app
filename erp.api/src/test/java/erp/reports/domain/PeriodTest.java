package erp.reports.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.FieldError;
import erp.shared.domain.Result;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PeriodTest {

    @ParameterizedTest
    @CsvSource({
        "2026-12-22, 2026-12-22",
        "2028-01-01, 2028-12-31",
        "2026-06-15, 2027-06-15",
        "2000-01-01, 2000-01-01",
        "2099-12-31, 2099-12-31"
    })
    void hasAtMostAWholeLeapYear(LocalDate from, LocalDate to) {
        assertThat(Period.check(from, to)).isEqualTo(Result.ok(new Period(from, to)));
    }

    @ParameterizedTest
    @CsvSource({
        "2026-12-22, 2026-12-21, to",
        "2026-06-15, 2027-06-16, to",
        "1999-12-31, 2000-01-01, from",
        "2099-12-31, 2100-01-01, to",
        "-999999999-01-01, +999999999-12-31, from to"
    })
    void refusesTheOthers(LocalDate from, LocalDate to, String fields) {
        assertThat(Period.check(from, to))
                .isInstanceOfSatisfying(
                        Result.Refused.class,
                        refused ->
                                assertThat(refused.refusal().errors())
                                        .containsExactlyElementsOf(
                                                Arrays.stream(fields.split(" "))
                                                        .map(field ->
                                                                new FieldError(
                                                                        field,
                                                                        "general.out_of_range"))
                                                        .toList()));
    }

    @Test
    void knowsEveryMonthAlsoWhenOnlyAPartBelongsToIt() {
        var period = new Period(LocalDate.of(2026, 11, 30), LocalDate.of(2027, 1, 1));

        assertThat(period.months())
                .containsExactly(
                        YearMonth.of(2026, 11), YearMonth.of(2026, 12), YearMonth.of(2027, 1));
    }
}
