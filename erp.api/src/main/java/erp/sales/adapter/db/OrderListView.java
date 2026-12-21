package erp.sales.adapter.db;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.order_list. Extends Repository, not JpaRepository, so there is no save. */
@Transactional(readOnly = true)
interface OrderListView extends Repository<OrderListRow, UUID> {

    Optional<OrderListRow> findByCreatedByAndRequestKey(UUID createdBy, UUID requestKey);
}
