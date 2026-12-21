package erp.inventory.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;

/** A correction of the stock: the difference in pieces, not the new quantity. */
public record StockAdjustment(int change, String reason) {

    public static final int MAX_CHANGE = 1_000_000;
    public static final int MAX_REASON = 200;

    /** The result is valid only when no check failed. */
    public static StockAdjustment check(Checks checks, Integer change, String reason) {
        return new StockAdjustment(checkChange(checks, change), checkReason(checks, reason));
    }

    private static int checkChange(Checks checks, Integer change) {
        if (change == null) {
            checks.required("change", null);
            return 0;
        }
        if (change == 0 || change < -MAX_CHANGE || change > MAX_CHANGE) {
            checks.add("change", GeneralErrors.OUT_OF_RANGE);
        }
        return change;
    }

    private static String checkReason(Checks checks, String reason) {
        if (reason == null || reason.isBlank()) {
            checks.add("reason", StockErrors.REASON_REQUIRED);
            return "";
        }
        return checks.text("reason", reason, MAX_REASON);
    }
}
