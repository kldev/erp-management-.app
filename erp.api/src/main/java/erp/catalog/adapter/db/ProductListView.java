package erp.catalog.adapter.db;

import erp.catalog.application.Products;
import erp.shared.adapter.db.TextSearch;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.product_list. Extends Repository, not JpaRepository, so there is no save. */
@Transactional(readOnly = true)
interface ProductListView
        extends Repository<ProductListRow, UUID>, JpaSpecificationExecutor<ProductListRow> {

    Optional<ProductListRow> findById(UUID id);

    List<ProductListRow> findByIdIn(Collection<UUID> ids);

    static Specification<ProductListRow> matching(Products.Filter filter) {
        return Specification.allOf(
                TextSearch.containing(filter.text(), "sku", "name"),
                equal("categoryId", filter.categoryId()),
                equal("active", filter.active()),
                equal("lowStock", filter.lowStock()));
    }

    /** Without a value the condition is simply true. */
    private static Specification<ProductListRow> equal(String column, Object value) {
        return (row, _, where) ->
                value == null ? where.conjunction() : where.equal(row.get(column), value);
    }
}
