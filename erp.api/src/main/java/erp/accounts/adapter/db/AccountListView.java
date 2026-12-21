package erp.accounts.adapter.db;

import erp.accounts.application.Accounts;
import erp.shared.adapter.db.TextSearch;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.account_list. Extends Repository, not JpaRepository, so there is no save. */
@Transactional(readOnly = true)
interface AccountListView
        extends Repository<AccountListRow, UUID>, JpaSpecificationExecutor<AccountListRow> {

    Optional<AccountListRow> findById(UUID id);

    /** Each condition is always present; without a value it is simply true. */
    static Specification<AccountListRow> matching(Accounts.Filter filter) {
        return Specification.allOf(
                TextSearch.containing(filter.text(), "name", "email"),
                (row, _, where) ->
                        filter.status() == null
                                ? where.conjunction()
                                : where.equal(row.get("status"), filter.status().code()),
                (row, _, where) ->
                        filter.role() == null
                                ? where.conjunction()
                                // Hibernate gives 0, not null as PostgreSQL does, when there is no
                                // such role.
                                : where.greaterThan(
                                        where.function(
                                                "array_position",
                                                Integer.class,
                                                row.get("roles"),
                                                where.literal(filter.role().code())),
                                        0));
    }
}
