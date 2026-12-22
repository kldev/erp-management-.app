package erp.purchasing.domain;

import erp.shared.domain.Refusal;
import erp.shared.domain.RefusalKind;

public final class PurchaseOrderErrors {

    public static final Refusal AUTHOR_CANNOT_APPROVE =
            Refusal.of("purchase_order.author_cannot_approve", RefusalKind.FORBIDDEN);
    public static final Refusal SUPPLIER_INACTIVE = conflict("supplier_inactive");
    public static final Refusal PRODUCT_INACTIVE = conflict("product_inactive");
    public static final Refusal NOT_DRAFT = conflict("not_draft");
    public static final Refusal NOT_SUBMITTED = conflict("not_submitted");
    public static final Refusal NOT_APPROVED = conflict("not_approved");
    public static final Refusal ALREADY_RECEIVED = conflict("already_received");
    public static final Refusal KEY_ALREADY_USED = conflict("key_already_used");

    public static final String NO_LINES = "purchase_order.no_lines";
    public static final String DUPLICATE_PRODUCT = "purchase_order.duplicate_product";

    private PurchaseOrderErrors() {}

    private static Refusal conflict(String name) {
        return Refusal.of("purchase_order." + name, RefusalKind.CONFLICT);
    }
}
