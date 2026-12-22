package erp.purchasing.application;

import erp.shared.application.Actor;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Agrees to spend the money. */
@Service
public class ApprovePurchaseOrder {

    private final PurchaseOrders purchases;
    private final ApprovalLimit limit;
    private final AggregateChange change;

    ApprovePurchaseOrder(PurchaseOrders purchases, ApprovalLimit limit, AggregateChange change) {
        this.purchases = purchases;
        this.limit = limit;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> purchases.find(id),
                purchase -> purchase.approve(Actor.current().id(), limit.forAuthor()),
                purchase -> purchases.saveApproved(purchase, version));
    }
}
