package erp.inventory.domain;

import erp.shared.domain.Refusal;
import erp.shared.domain.RefusalKind;

public final class StockErrors {

    public static final Refusal NOT_ENOUGH = Refusal.of("stock.not_enough", RefusalKind.CONFLICT);

    public static final String REASON_REQUIRED = "stock.reason_required";

    private StockErrors() {}
}
