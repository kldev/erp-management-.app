package erp.invoicing.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import java.time.LocalDate;

public final class DueDate {

    /** Nobody means the year 26 or 20261, they are slips while typing a date. */
    private static final LocalDate MIN = LocalDate.of(2000, 1, 1);

    private static final LocalDate MAX = LocalDate.of(2099, 12, 31);

    private DueDate() {}

    /** May be in the past: only sending the invoice needs a date that has not passed. */
    public static LocalDate check(Checks checks, String field, LocalDate date) {
        checks.required(field, date);
        if (date != null && (date.isBefore(MIN) || date.isAfter(MAX))) {
            checks.add(field, GeneralErrors.OUT_OF_RANGE);
        }
        return date;
    }
}
