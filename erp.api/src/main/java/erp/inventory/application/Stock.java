package erp.inventory.application;

import erp.inventory.domain.StockAdjustment;
import java.util.UUID;

/** Port. Methods that change data need an open write session. */
public interface Stock {

    boolean hasProduct(UUID productId);

    /** Refused when the stock would go below zero. */
    void adjust(UUID movementId, UUID productId, StockAdjustment adjustment);
}
