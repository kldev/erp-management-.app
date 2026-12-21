package erp.sales.adapter.db;

import erp.sales.application.Customers;
import erp.shared.adapter.db.TextSearch;
import erp.shared.domain.TaxNumber;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.customer_list. Extends Repository, not JpaRepository, so there is no save. */
@Transactional(readOnly = true)
interface CustomerListView
        extends Repository<CustomerListRow, UUID>, JpaSpecificationExecutor<CustomerListRow> {

    Optional<CustomerListRow> findById(UUID id);

    static Specification<CustomerListRow> matching(Customers.Filter filter) {
        return Specification.allOf(
                containing(filter.text()),
                equal("kind", filter.kind() == null ? null : filter.kind().code()),
                equal("active", filter.active()));
    }

    /** A tax number may be typed with separators, but it is saved without them. */
    private static Specification<CustomerListRow> containing(String text) {
        Specification<CustomerListRow> inTexts = TextSearch.containing(text, "name", "email");
        var number = TaxNumber.withoutSeparators(text);
        // Nothing but separators would be found in every number.
        return number.isEmpty() ? inTexts : inTexts.or(TextSearch.containing(number, "taxId"));
    }

    /** Without a value the condition is simply true. */
    private static Specification<CustomerListRow> equal(String column, Object value) {
        return (row, _, where) ->
                value == null ? where.conjunction() : where.equal(row.get(column), value);
    }
}
