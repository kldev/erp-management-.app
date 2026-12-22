package erp.invoicing.domain;

import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Refusal;
import erp.shared.domain.RefusalKind;

public final class InvoiceErrors {

    public static final Refusal ORDER_ALREADY_INVOICED = conflict("order_already_invoiced");
    public static final Refusal ORDER_CANCELLED = conflict("order_cancelled");
    public static final Refusal NOT_DRAFT = conflict("not_draft");
    public static final Refusal LINES_FROM_ORDER = conflict("lines_from_order");
    public static final Refusal DUE_DATE_PASSED = conflict("due_date_passed");
    public static final Refusal NOT_SENT = conflict("not_sent");
    public static final Refusal ALREADY_PAID = conflict("already_paid");
    public static final Refusal CUSTOMER_INACTIVE = conflict("customer_inactive");

    public static final Refusal VAT_NUMBER_NOT_CHECKED = conflict("vat_number_not_checked");
    public static final Refusal EVIDENCE_NOT_NEEDED = conflict("evidence_not_needed");

    /** The customer has become a person since the goods were ordered for another EU country. */
    public static final Refusal COUNTRY_NOT_SUPPORTED =
            Refusal.of(GeneralErrors.COUNTRY_NOT_SUPPORTED, RefusalKind.CONFLICT);

    public static final String NO_LINES = "invoice.no_lines";

    private InvoiceErrors() {}

    private static Refusal conflict(String name) {
        return Refusal.of("invoice." + name, RefusalKind.CONFLICT);
    }
}
