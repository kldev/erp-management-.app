package erp.sales.adapter.db;

import erp.sales.application.Orders;
import erp.sales.domain.OrderStatus;
import erp.shared.adapter.db.TextSearch;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.order_list. Extends Repository, not JpaRepository, so there is no save. */
@Transactional(readOnly = true)
interface OrderListView
        extends Repository<OrderListRow, UUID>, JpaSpecificationExecutor<OrderListRow> {

    Optional<OrderListRow> findById(UUID id);

    Optional<OrderListRow> findByCreatedByAndRequestKey(UUID createdBy, UUID requestKey);

    static Specification<OrderListRow> matching(Orders.Filter filter) {
        return Specification.allOf(
                TextSearch.containing(filter.text(), "number", "customerName"),
                equal("status", filter.status() == null ? null : filter.status().code()),
                equal("customerId", filter.customerId()),
                invoiced(filter.invoiced()));
    }

    /** Without an invoice means those that still need one, so not the cancelled ones. */
    private static Specification<OrderListRow> invoiced(Boolean invoiced) {
        return (row, _, where) -> {
            if (invoiced == null) {
                return where.conjunction();
            }
            return invoiced
                    ? where.isNotNull(row.get("invoiceId"))
                    : where.and(
                            where.isNull(row.get("invoiceId")),
                            where.notEqual(row.get("status"), OrderStatus.CANCELLED.code()));
        };
    }

    /** Without a value the condition is simply true. */
    private static Specification<OrderListRow> equal(String column, Object value) {
        return (row, _, where) ->
                value == null ? where.conjunction() : where.equal(row.get(column), value);
    }
}
