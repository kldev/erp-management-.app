package erp.invoicing.adapter.db;

import erp.invoicing.application.Invoices;
import erp.shared.adapter.db.TextSearch;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.invoice_list. Extends Repository, not JpaRepository, so there is no save. */
@Transactional(readOnly = true)
interface InvoiceListView
        extends Repository<InvoiceListRow, UUID>, JpaSpecificationExecutor<InvoiceListRow> {

    Optional<InvoiceListRow> findById(UUID id);

    boolean existsByOrderIdAndStatusNot(UUID orderId, String status);

    /** The constants let the database use the index made for this question. */
    @Query(
            "select invoice from InvoiceListRow invoice where invoice.status = 'draft'"
                    + " and invoice.deliveryCountry <> 'PL' order by invoice.createdAt")
    List<InvoiceListRow> findDraftsAbroad();

    static Specification<InvoiceListRow> matching(Invoices.Filter filter) {
        return Specification.allOf(
                TextSearch.containing(filter.text(), "number", "orderNumber", "buyerName"),
                equal("status", filter.status() == null ? null : filter.status().code()),
                equal("overdue", filter.overdue()),
                equal("evidenceMissing", filter.evidenceMissing()),
                equal("customerId", filter.customerId()));
    }

    /** Without a value the condition is simply true. */
    private static Specification<InvoiceListRow> equal(String column, Object value) {
        return (row, _, where) ->
                value == null ? where.conjunction() : where.equal(row.get(column), value);
    }
}
