package erp.purchasing.application;

import erp.purchasing.domain.PurchaseOrder;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Nothing has come yet, so the stock stays as it is. */
@Service
public class CancelPurchaseOrder {

    private final PurchaseOrders purchases;
    private final AggregateChange change;

    CancelPurchaseOrder(PurchaseOrders purchases, AggregateChange change) {
        this.purchases = purchases;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> purchases.find(id),
                PurchaseOrder::cancel,
                purchase -> purchases.saveCancelled(purchase, version));
    }
}
