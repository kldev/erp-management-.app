package erp.sales.adapter.db;

import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the view app.order_line_list. Extends Repository, not JpaRepository, so there is no save.
 */
@Transactional(readOnly = true)
interface OrderLineView extends Repository<OrderLineRow, OrderLineRow.Key> {

    List<OrderLineRow> findByOrderIdOrderByPosition(UUID orderId);
}
