package erp.inventory.application;

import erp.inventory.domain.StockAdjustment;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import erp.shared.domain.Uuid7;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class AdjustStock {

    private final Stock stock;
    private final WriteSession writeSession;

    AdjustStock(Stock stock, WriteSession writeSession) {
        this.stock = stock;
        this.writeSession = writeSession;
    }

    /**
     * Returns the identifier of the movement. The quantity is not checked here: only the database
     * knows it at the moment of the change.
     */
    public Result<UUID> handle(UUID productId, Integer change, String reason) {
        var checks = new Checks();
        var adjustment = StockAdjustment.check(checks, change, reason);
        if (checks.failed()) {
            return checks.refused();
        }
        if (!stock.hasProduct(productId)) {
            return Result.refused(GeneralErrors.NOT_FOUND);
        }
        return Result.ok(
                writeSession.execute(() -> {
                    var movementId = Uuid7.create();
                    stock.adjust(movementId, productId, adjustment);
                    return movementId;
                }));
    }
}
