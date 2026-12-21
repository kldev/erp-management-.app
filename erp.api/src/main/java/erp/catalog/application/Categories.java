package erp.catalog.application;

import erp.catalog.domain.Category;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port. Methods that change data need an open write session. The ones with a version return the new
 * one.
 */
public interface Categories {

    Optional<Category> find(UUID id);

    /** All of them, sorted by name. There are only dozens, and a form needs the whole list. */
    List<Category> list();

    void create(UUID id, String name);

    long saveName(Category category, long expectedVersion);

    long saveStatus(Category category, long expectedVersion);
}
