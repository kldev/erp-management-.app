package erp.catalog.application;

import erp.catalog.domain.Product;
import erp.shared.application.Chunk;
import java.util.Optional;
import java.util.UUID;

/**
 * Port. Methods that change data need an open write session. The ones with a version return the new
 * one.
 */
public interface Products {

    /** A null field means no filter. The text is a part of the SKU or name. */
    record Filter(String text, UUID categoryId, Boolean active) {}

    /** For people, who want to see the category and not its identifier. */
    record Shown(Product product, String categoryName, boolean categoryActive) {}

    Optional<Product> find(UUID id);

    Optional<Shown> show(UUID id);

    Chunk<Shown> list(Filter filter, int page, int size);

    void create(Product product);

    long saveDetails(Product product, long expectedVersion);

    long saveStatus(Product product, long expectedVersion);
}
