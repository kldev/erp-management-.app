package erp.purchasing.adapter.db;

import erp.purchasing.application.PurchaseOrders;
import erp.shared.adapter.db.TextSearch;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the view app.purchase_order_list. Extends Repository, not JpaRepository, so there is no
 * save.
 */
@Transactional(readOnly = true)
interface PurchaseOrderListView
        extends Repository<PurchaseOrderListRow, UUID>,
                JpaSpecificationExecutor<PurchaseOrderListRow> {

    Optional<PurchaseOrderListRow> findById(UUID id);

    Optional<PurchaseOrderListRow> findByCreatedByAndRequestKey(UUID createdBy, UUID requestKey);

    static Specification<PurchaseOrderListRow> matching(PurchaseOrders.Filter filter) {
        return Specification.allOf(
                TextSearch.containing(filter.text(), "number", "supplierName"),
                equal("status", filter.status() == null ? null : filter.status().code()),
                equal("supplierId", filter.supplierId()));
    }

    /** Without a value the condition is simply true. */
    private static Specification<PurchaseOrderListRow> equal(String column, Object value) {
        return (row, _, where) ->
                value == null ? where.conjunction() : where.equal(row.get(column), value);
    }
}
