package erp.catalog.domain;

import erp.shared.domain.Result;
import erp.shared.domain.Versioned;
import java.util.UUID;

/** Changing a product never changes documents, because they keep their own copy of its data. */
public record Product(UUID id, ProductDetails details, boolean active, long version)
        implements Versioned {

    /** The category is the one the details point at. */
    public static Result<Product> create(UUID id, ProductDetails details, Category category) {
        return category.active()
                ? Result.ok(new Product(id, details, true, 1))
                : Result.refused(CatalogErrors.CATEGORY_INACTIVE);
    }

    /** A product keeps the category it already has, also an inactive one. */
    public Result<Product> change(ProductDetails newDetails, Category category) {
        return category.active() || category.id().equals(details.categoryId())
                ? Result.ok(new Product(id, newDetails, active, version))
                : Result.refused(CatalogErrors.CATEGORY_INACTIVE);
    }

    public Result<Product> activate() {
        return Result.ok(new Product(id, details, true, version));
    }

    public Result<Product> deactivate() {
        return Result.ok(new Product(id, details, false, version));
    }
}
