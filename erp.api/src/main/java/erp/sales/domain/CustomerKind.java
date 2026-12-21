package erp.sales.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import java.util.Arrays;
import java.util.Optional;

public enum CustomerKind {
    COMPANY("company"),
    PERSON("person");

    private final String code;

    CustomerKind(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static Optional<CustomerKind> of(String code) {
        return Arrays.stream(values()).filter(kind -> kind.code.equals(code)).findFirst();
    }

    /** Empty when the kind is missing or unknown, and then its error is already added. */
    public static Optional<CustomerKind> check(Checks checks, String field, String code) {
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
}
