package erp.purchasing.application;

import erp.purchasing.domain.PurchaseOrder;
import erp.shared.application.WriteSession;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Deletes a draft. Nothing is left to repeat it on, so the second time it is not found. */
@Service
public class DeletePurchaseOrder {

    private final PurchaseOrders purchases;
    private final WriteSession writeSession;

    DeletePurchaseOrder(PurchaseOrders purchases, WriteSession writeSession) {
        this.purchases = purchases;
        this.writeSession = writeSession;
    }

    /** Returns the identifier of the deleted purchase. */
    public Result<UUID> handle(UUID id, long version) {
        var found = purchases.find(id);
        if (found.isEmpty()) {
            return Result.refused(GeneralErrors.NOT_FOUND);
        }
        return switch (found.get().delete()) {
            case Result.Refused<PurchaseOrder>(var refusal) -> Result.refused(refusal);
            case Result.Ok<PurchaseOrder>(var purchase) ->
                    Result.ok(
                            writeSession.execute(() -> {
                                purchases.delete(purchase, version);
                                return purchase.id();
                            }));
        };
    }
}
