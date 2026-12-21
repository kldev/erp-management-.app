package erp.catalog.adapter.db;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.category_list. Extends Repository, not JpaRepository, so there is no save. */
@Transactional(readOnly = true)
interface CategoryListView extends Repository<CategoryListRow, UUID> {

    Optional<CategoryListRow> findById(UUID id);

    List<CategoryListRow> findAll(Sort sort);
}
