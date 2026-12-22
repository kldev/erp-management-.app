package erp.reports.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Stream;

/** Days of a report, with both ends. */
public record Period(LocalDate from, LocalDate to) {

    /** Enough for a whole leap year. */
    public static final int MAX_DAYS = 366;

    // The same limits as for a due date. Java knows years that the database does not.
    private static final LocalDate FIRST = LocalDate.of(2000, 1, 1);
    private static final LocalDate LAST = LocalDate.of(2099, 12, 31);

    public static Result<Period> check(LocalDate from, LocalDate to) {
        var checks = new Checks();
        if (isUnknown(from)) {
            checks.add("from", GeneralErrors.OUT_OF_RANGE);
        }
        if (isUnknown(to)
                || (!checks.failed()
                        && (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) >= MAX_DAYS))) {
            checks.add("to", GeneralErrors.OUT_OF_RANGE);
        }
        return checks.failed() ? checks.refused() : Result.ok(new Period(from, to));
    }

    /** Also those of which only a part belongs to the period. */
    public List<YearMonth> months() {
        var last = YearMonth.from(to);
        return Stream.iterate(
                        YearMonth.from(from),
                        month -> !month.isAfter(last),
                        month -> month.plusMonths(1))
                .toList();
    }

    private static boolean isUnknown(LocalDate day) {
        return day.isBefore(FIRST) || day.isAfter(LAST);
    }
}
