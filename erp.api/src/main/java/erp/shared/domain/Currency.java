package erp.shared.domain;

import java.util.Arrays;

/** Currencies the company works in. */
public enum Currency {
    PLN,
    EUR;

    /** The currency of a document. The result is valid only when no check failed. */
    public static Currency check(Checks checks, String field, String code) {
        if (code == null || code.isBlank()) {
            checks.add(field, GeneralErrors.REQUIRED);
            return PLN;
        }
        var found = Arrays.stream(values()).filter(known -> known.name().equals(code)).findFirst();
        if (found.isEmpty()) {
            checks.add(field, GeneralErrors.CURRENCY_NOT_SUPPORTED);
        }
        return found.orElse(PLN);
    }
}
