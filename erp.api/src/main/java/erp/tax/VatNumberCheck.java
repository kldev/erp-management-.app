package erp.tax;

import erp.shared.domain.VatNumberStatus;
import java.time.Instant;

/**
 * The result of one day. Only a confirmation without VIES has a person and the reason that this
 * person gave.
 */
public record VatNumberCheck(boolean valid, Instant checkedAt, String confirmedBy, String note) {

    public VatNumberStatus status() {
        return valid ? VatNumberStatus.VALID : VatNumberStatus.INVALID;
    }

    public boolean manual() {
        return confirmedBy != null;
    }
}
