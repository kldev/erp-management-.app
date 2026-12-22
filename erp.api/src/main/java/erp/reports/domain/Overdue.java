package erp.reports.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** How long after its due date an invoice is still not paid. */
public enum Overdue {
    NOT_YET,
    UP_TO_30_DAYS,
    UP_TO_60_DAYS,
    UP_TO_90_DAYS,
    LONGER;

    /** On the due date itself there is still time to pay. */
    public static Overdue on(LocalDate today, LocalDate dueDate) {
        var days = ChronoUnit.DAYS.between(dueDate, today);
        if (days <= 0) {
            return NOT_YET;
        }
        if (days <= 30) {
            return UP_TO_30_DAYS;
        }
        if (days <= 60) {
            return UP_TO_60_DAYS;
        }
        return days <= 90 ? UP_TO_90_DAYS : LONGER;
    }
}
