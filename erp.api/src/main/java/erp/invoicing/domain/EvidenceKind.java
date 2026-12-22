package erp.invoicing.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import java.util.Arrays;
import java.util.Optional;

public enum EvidenceKind {
    /** The international consignment note of a road carrier. */
    CMR("cmr"),
    CARRIER_CONFIRMATION("carrier_confirmation"),
    BUYER_CONFIRMATION("buyer_confirmation"),
    OTHER("other");

    private final String code;

    EvidenceKind(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    /** Empty when the kind is missing or unknown, and then its error is already added. */
    public static Optional<EvidenceKind> check(Checks checks, String field, String code) {
        var kind = of(code);
        if (kind.isEmpty()) {
            checks.add(
                    field,
                    code == null || code.isBlank()
                            ? GeneralErrors.REQUIRED
                            : GeneralErrors.INVALID_FORMAT);
        }
        return kind;
    }

    public static Optional<EvidenceKind> of(String code) {
        return Arrays.stream(values()).filter(kind -> kind.code.equals(code)).findFirst();
    }
}
