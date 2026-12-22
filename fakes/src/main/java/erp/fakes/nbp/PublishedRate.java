package erp.fakes.nbp;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

/** A made-up rate of the euro. It depends only on the day, so it is the same after each start. */
record PublishedRate(String no, LocalDate effectiveDate, BigDecimal mid) {

    /** Both days are included. There are no tables at weekends, but holidays are not known here. */
    static List<PublishedRate> between(LocalDate from, LocalDate to) {
        return from.datesUntil(to.plusDays(1))
                .filter(PublishedRate::isWorkingDay)
                .map(PublishedRate::on)
                .toList();
    }

    private static PublishedRate on(LocalDate day) {
        var table =
                day.withDayOfYear(1)
                        .datesUntil(day.plusDays(1))
                        .filter(PublishedRate::isWorkingDay)
                        .count();
        // From 4.2000 to 4.4000.
        var mid = BigDecimal.valueOf(42_000 + Math.floorMod(day.toEpochDay() * 37, 2001), 4);
        return new PublishedRate("%03d/A/NBP/%d".formatted(table, day.getYear()), day, mid);
    }

    private static boolean isWorkingDay(LocalDate day) {
        return day.getDayOfWeek() != DayOfWeek.SATURDAY && day.getDayOfWeek() != DayOfWeek.SUNDAY;
    }
}
