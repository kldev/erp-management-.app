package erp.inventory.adapter.db;

import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the view app.stock_movement_list. Extends Repository, not JpaRepository, so there is no
 * save.
 */
@Transactional(readOnly = true)
interface StockMovementView extends Repository<StockMovementRow, UUID> {

    /** By the position: a time does not say which of two changes made at once was first. */
    Slice<StockMovementRow> findByProductIdOrderByPositionDesc(UUID productId, Pageable page);
}
