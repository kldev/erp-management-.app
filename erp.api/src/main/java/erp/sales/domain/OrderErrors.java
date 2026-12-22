package erp.sales.domain;

import erp.shared.domain.Refusal;
import erp.shared.domain.RefusalKind;

public final class OrderErrors {

    public static final Refusal CUSTOMER_INACTIVE =
            Refusal.of("order.customer_inactive", RefusalKind.CONFLICT);
    public static final Refusal PRODUCT_INACTIVE =
            Refusal.of("order.product_inactive", RefusalKind.CONFLICT);
    public static final Refusal NOT_PENDING = Refusal.of("order.not_pending", RefusalKind.CONFLICT);
    public static final Refusal NOT_SHIPPED = Refusal.of("order.not_shipped", RefusalKind.CONFLICT);
    public static final Refusal HAS_ACTIVE_INVOICE =
            Refusal.of("order.has_active_invoice", RefusalKind.CONFLICT);
    public static final Refusal KEY_ALREADY_USED =
            Refusal.of("order.key_already_used", RefusalKind.CONFLICT);

    public static final String NO_LINES = "order.no_lines";
    public static final String DUPLICATE_PRODUCT = "order.duplicate_product";
    public static final String INVALID_DISCOUNT = "order.invalid_discount";

    private OrderErrors() {}
}
