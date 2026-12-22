package erp.inventory.adapter.db;

import erp.inventory.DocumentStock.Document;
import erp.inventory.DocumentStock.DocumentType;
import erp.inventory.application.Stock;
import erp.inventory.domain.MovementType;
import erp.inventory.domain.StockAdjustment;
import erp.shared.application.Chunk;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Reads from views through JPA, writes with procedures through JDBC. */
@Component
class DbStock implements Stock {

    private final ProductStockView products;
    private final StockMovementView movements;
    private final JdbcClient db;

    DbStock(
            ProductStockView products,
            StockMovementView movements,
            @Qualifier("writeJdbc") JdbcClient db) {
        this.products = products;
        this.movements = movements;
        this.db = db;
    }

    @Override
    public boolean hasProduct(UUID productId) {
        return products.existsById(productId);
    }

    @Override
    public Chunk<Movement> movements(UUID productId, int page, int size) {
        var slice =
                movements.findByProductIdOrderByPositionDesc(productId, PageRequest.of(page, size));
        return new Chunk<>(
                slice.getContent().stream().map(DbStock::toMovement).toList(), slice.hasNext());
    }

    @Override
    public void adjust(UUID movementId, UUID productId, StockAdjustment adjustment) {
        db.sql("call app.stock_adjust(?, ?, ?, ?)")
                .params(movementId, productId, adjustment.change(), adjustment.reason())
                .update();
    }

    private static Movement toMovement(StockMovementRow row) {
        return new Movement(
                row.id,
                MovementType.of(row.type).orElseThrow(),
                row.change,
                row.quantityAfter,
                row.reason,
                row.createdAt,
                row.createdByName,
                toDocument(row));
    }

    private static Document toDocument(StockMovementRow row) {
        return row.documentType == null
                ? null
                : new Document(
                        DocumentType.of(row.documentType).orElseThrow(),
                        row.documentId,
                        row.documentNumber);
    }
}
