package erp.inventory.adapter.db;

import java.util.UUID;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.product_stock. Extends Repository, not JpaRepository, so there is no save. */
@Transactional(readOnly = true)
interface ProductStockView extends Repository<ProductStockRow, UUID> {

    boolean existsById(UUID productId);
}
