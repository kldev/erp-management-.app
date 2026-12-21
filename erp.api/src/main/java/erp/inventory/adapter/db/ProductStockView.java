package erp.inventory.adapter.db;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.product_stock. Extends Repository, not JpaRepository, so there is no save. */
@Transactional(readOnly = true)
interface ProductStockView extends Repository<ProductStockRow, UUID> {

    boolean existsById(UUID productId);

    List<ProductStockRow> findByProductIdIn(Collection<UUID> productIds);
}
