package erp.catalog.adapter.db;

import erp.catalog.application.Categories;
import erp.catalog.domain.Category;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Reads from a view through JPA, writes with procedures through JDBC. */
@Component
class DbCategories implements Categories {

    private final CategoryListView rows;
    private final JdbcClient db;

    DbCategories(CategoryListView rows, @Qualifier("writeJdbc") JdbcClient db) {
        this.rows = rows;
        this.db = db;
    }

    @Override
    public Optional<Category> find(UUID id) {
        return rows.findById(id).map(DbCategories::toDomain);
    }

    @Override
    public List<Category> list() {
        return rows.findAll(Sort.by("name", "id")).stream().map(DbCategories::toDomain).toList();
    }

    @Override
    public void create(UUID id, String name) {
        db.sql("call app.category_create(?, ?)").params(id, name).update();
    }

    @Override
    public long saveName(Category category, long expectedVersion) {
        return newVersion(
                "call app.category_rename(?, ?, ?)",
                category.id(),
                expectedVersion,
                category.name());
    }

    @Override
    public long saveStatus(Category category, long expectedVersion) {
        return newVersion(
                "call app.category_set_active(?, ?, ?)",
                category.id(),
                expectedVersion,
                category.active());
    }

    /** Procedures take the expected version and give back the new one in the same parameter. */
    private long newVersion(String call, Object... parameters) {
        return db.sql(call).params(parameters).query(Long.class).single();
    }

    private static Category toDomain(CategoryListRow row) {
        return new Category(row.id, row.name, row.active, row.version);
    }
}
