package erp.purchasing.application;

import erp.purchasing.application.PurchaseOrders.FirstRequest;
import erp.purchasing.domain.PurchaseOrder;
import erp.purchasing.domain.PurchaseOrderDraft;
import erp.purchasing.domain.PurchaseOrderErrors;
import erp.shared.application.Actor;
import erp.shared.application.RefusedException;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import erp.shared.domain.Uuid7;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Saves a draft. A request repeated with the same key gives the same purchase, whatever has
 * happened to it since then.
 */
@Service
public class CreatePurchaseOrder {

    public static final String KEY_FIELD = "Idempotency-Key";

    /** The same for the first request and for every repeated one, so without the version. */
    public record Created(UUID id, String number) {}

    private final PurchaseOrders purchases;
    private final PurchaseReferences references;
    private final WriteSession writeSession;

    CreatePurchaseOrder(
            PurchaseOrders purchases, PurchaseReferences references, WriteSession writeSession) {
        this.purchases = purchases;
        this.references = references;
        this.writeSession = writeSession;
    }

    public Result<Created> handle(UUID requestKey, PurchaseOrderDraft.Input input) {
        var checks = new Checks();
        checks.required(KEY_FIELD, requestKey);
        var draft = PurchaseOrderDraft.check(checks, input);
        if (!checks.failed()) {
            // Before the supplier and the products, which may have changed since.
            var first = purchases.findByRequestKey(requestKey);
            if (first.isPresent()) {
                return repeated(first.get(), draft);
            }
        }
        var supplier = references.findSupplier(checks, draft.supplierId());
        var products = references.findProducts(checks, draft.lines());
        if (checks.failed()) {
            return checks.refused();
        }
        var decision =
                PurchaseOrder.create(
                        Uuid7.create(),
                        Actor.current().id(),
                        draft,
                        supplier.orElseThrow(),
                        products);
        return switch (decision) {
            case Result.Refused<PurchaseOrder>(var refusal) -> Result.refused(refusal);
            case Result.Ok<PurchaseOrder>(var purchase) -> save(purchase, requestKey, draft);
        };
    }

    private Result<Created> save(
            PurchaseOrder purchase, UUID requestKey, PurchaseOrderDraft draft) {
        try {
            return Result.ok(
                    writeSession.execute(() ->
                            new Created(
                                    purchase.id(),
                                    purchases.create(purchase, requestKey, draft.digest()))));
        } catch (RefusedException e) {
            if (!e.refusal().equals(PurchaseOrderErrors.KEY_ALREADY_USED)) {
                throw e;
            }
            // The same request came twice at once and the other one was first. Its draft may
            // already be deleted, and then the caller has to decide what to do.
            return purchases
                    .findByRequestKey(requestKey)
                    .map(first -> repeated(first, draft))
                    .orElseThrow(() -> e);
        }
    }

    private static Result<Created> repeated(FirstRequest first, PurchaseOrderDraft draft) {
        return first.digest().equals(draft.digest())
                ? Result.ok(new Created(first.id(), first.number()))
                : Result.refused(PurchaseOrderErrors.KEY_ALREADY_USED);
    }
}
