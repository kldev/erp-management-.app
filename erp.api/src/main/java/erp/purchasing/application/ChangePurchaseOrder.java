package erp.purchasing.application;

import erp.purchasing.domain.PurchaseOrderDraft;
import erp.shared.application.Actor;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Replaces the whole content of a draft. */
@Service
public class ChangePurchaseOrder {

    private final PurchaseOrders purchases;
    private final PurchaseReferences references;
    private final AggregateChange change;

    ChangePurchaseOrder(
            PurchaseOrders purchases, PurchaseReferences references, AggregateChange change) {
        this.purchases = purchases;
        this.references = references;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, PurchaseOrderDraft.Input input) {
        var checks = new Checks();
        checks.required("version", version);
        var draft = PurchaseOrderDraft.check(checks, input);
        var supplier = references.findSupplier(checks, draft.supplierId());
        var products = references.findProducts(checks, draft.lines());
        return change.apply(
                checks,
                () -> purchases.find(id),
                purchase ->
                        purchase.change(
                                Actor.current().id(), draft, supplier.orElseThrow(), products),
                purchase -> purchases.saveContent(purchase, version));
    }
}
