package erp.purchasing.adapter.db;

import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the view app.purchase_order_line_list. Extends Repository, not JpaRepository, so there is
 * no save.
 */
@Transactional(readOnly = true)
interface PurchaseOrderLineView extends Repository<PurchaseOrderLineRow, PurchaseOrderLineRow.Key> {

    List<PurchaseOrderLineRow> findByPurchaseOrderIdOrderByPosition(UUID purchaseOrderId);
}
