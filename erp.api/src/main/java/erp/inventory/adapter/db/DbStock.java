package erp.inventory.adapter.db;

import erp.inventory.application.Stock;
import erp.inventory.domain.StockAdjustment;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Reads from views through JPA, writes with procedures through JDBC. */
@Component
class DbStock implements Stock {

    private final ProductStockView products;
    private final JdbcClient db;

    DbStock(ProductStockView products, @Qualifier("writeJdbc") JdbcClient db) {
        this.products = products;
        this.db = db;
    }

    @Override
    public boolean hasProduct(UUID productId) {
        return products.existsById(productId);
    }

    @Override
    public void adjust(UUID movementId, UUID productId, StockAdjustment adjustment) {
        db.sql("call app.stock_adjust(?, ?, ?, ?)")
                .params(movementId, productId, adjustment.change(), adjustment.reason())
                .update();
    }
}
