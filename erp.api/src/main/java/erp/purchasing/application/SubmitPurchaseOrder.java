package erp.purchasing.application;

import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** From now on the content is fixed and waits for an approval. */
@Service
public class SubmitPurchaseOrder {

    private final PurchaseOrders purchases;
    private final PurchaseReferences references;
    private final AggregateChange change;

    SubmitPurchaseOrder(
            PurchaseOrders purchases, PurchaseReferences references, AggregateChange change) {
        this.purchases = purchases;
        this.references = references;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> purchases.find(id),
                purchase ->
                        purchase.submit(
                                references.supplierOf(purchase), references.productsOf(purchase)),
                purchase -> purchases.saveSubmitted(purchase, version));
    }
}
