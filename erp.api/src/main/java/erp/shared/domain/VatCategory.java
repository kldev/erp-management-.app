package erp.shared.domain;

import java.util.Arrays;
import java.util.Optional;

/** The kind of a VAT rate. The rate itself depends on the country and the date. */
public enum VatCategory {
    STANDARD("standard"),
    REDUCED("reduced"),
    SUPER_REDUCED("super_reduced"),
    ZERO("zero");

    private final String code;

    VatCategory(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static Optional<VatCategory> of(String code) {
        return Arrays.stream(values()).filter(category -> category.code.equals(code)).findFirst();
    }

    /** The result is valid only when no check failed. */
    public static VatCategory check(Checks checks, String field, String code) {
        if (code == null || code.isBlank()) {
            checks.add(field, GeneralErrors.REQUIRED);
            return STANDARD;
        }
        return of(code).orElseGet(() -> {
            checks.add(field, GeneralErrors.UNKNOWN_VAT_CATEGORY);
            return STANDARD;
        });
    }
}
