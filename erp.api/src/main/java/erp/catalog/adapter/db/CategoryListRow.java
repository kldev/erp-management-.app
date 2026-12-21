package erp.catalog.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.category_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "category_list")
class CategoryListRow {

    @Id UUID id;

    String name;
    boolean active;
    long version;

    protected CategoryListRow() {}
}
