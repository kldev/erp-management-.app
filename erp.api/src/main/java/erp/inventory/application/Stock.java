package erp.inventory.application;

import erp.inventory.DocumentStock.Document;
import erp.inventory.domain.MovementType;
import erp.inventory.domain.StockAdjustment;
import erp.shared.application.Chunk;
import java.time.Instant;
import java.util.UUID;

/** Port. Methods that change data need an open write session. */
public interface Stock {

    /** An adjustment has a reason, every other movement has a document. The other one is null. */
    record Movement(
            UUID id,
            MovementType type,
            int change,
            int quantityAfter,
            String reason,
            Instant createdAt,
            String createdByName,
            Document document) {}

    boolean hasProduct(UUID productId);

    /** From the newest one. */
    Chunk<Movement> movements(UUID productId, int page, int size);

    /** Refused when the stock would go below zero. */
    void adjust(UUID movementId, UUID productId, StockAdjustment adjustment);
}
