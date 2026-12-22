package erp.purchasing.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.TaxNumber;

/** Which company the supplier is. The name and the tax number are corrected together. */
public record SupplierIdentity(String name, TaxNumber taxNumber) {

    public static final int MAX_NAME = 200;

    /** The result is valid only when no check failed. */
    public static SupplierIdentity check(Checks checks, String name, TaxNumber.Input taxNumber) {
        return new SupplierIdentity(
                checks.text("name", name, MAX_NAME),
                TaxNumber.check(checks, "taxNumber", taxNumber));
    }
}
