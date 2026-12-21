package erp.sales.domain;

import erp.shared.domain.Refusal;
import erp.shared.domain.RefusalKind;

public final class SalesErrors {

    public static final Refusal TAX_NUMBER_TAKEN =
            Refusal.of("customer.tax_number_taken", RefusalKind.CONFLICT);

    public static final String TAX_NUMBER_REQUIRED = "customer.tax_number_required";
    public static final String TAX_NUMBER_NOT_ALLOWED = "customer.tax_number_not_allowed";

    private SalesErrors() {}
}
