package erp.purchasing.adapter.db;

import erp.purchasing.application.Suppliers;
import erp.shared.adapter.db.TextSearch;
import erp.shared.domain.TaxNumber;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.supplier_list. Extends Repository, not JpaRepository, so there is no save. */
@Transactional(readOnly = true)
interface SupplierListView
        extends Repository<SupplierListRow, UUID>, JpaSpecificationExecutor<SupplierListRow> {

    Optional<SupplierListRow> findById(UUID id);

    static Specification<SupplierListRow> matching(Suppliers.Filter filter) {
        return Specification.allOf(containing(filter.text()), hasStatus(filter.active()));
    }

    /** A tax number may be typed with separators, but it is saved without them. */
    private static Specification<SupplierListRow> containing(String text) {
        Specification<SupplierListRow> inTexts = TextSearch.containing(text, "name", "email");
        var number = TaxNumber.withoutSeparators(text);
        // Nothing but separators would be found in every number.
        return number.isEmpty() ? inTexts : inTexts.or(TextSearch.containing(number, "taxId"));
    }

    /** Without a value the condition is simply true. */
    private static Specification<SupplierListRow> hasStatus(Boolean active) {
        return (row, _, where) ->
                active == null ? where.conjunction() : where.equal(row.get("active"), active);
    }
}
