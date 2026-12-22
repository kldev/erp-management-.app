package erp.purchasing.domain;

import erp.shared.domain.Refusal;
import erp.shared.domain.RefusalKind;

public final class SupplierErrors {

    public static final Refusal TAX_NUMBER_TAKEN =
            Refusal.of("supplier.tax_number_taken", RefusalKind.CONFLICT);

    private SupplierErrors() {}
}
