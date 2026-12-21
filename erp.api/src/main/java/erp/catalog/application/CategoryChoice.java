package erp.catalog.application;

import erp.catalog.domain.Category;
import erp.catalog.domain.Product;
import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/** Finds the category given in a request, before the domain decides whether it may be used. */
@Component
class CategoryChoice {

    private final Categories categories;

    CategoryChoice(Categories categories) {
        this.categories = categories;
    }

    /**
     * The category may become inactive before the write. Nobody waits for that, because the result
     * is the same as if the product had been saved a moment earlier.
     */
    Result<Product> decide(UUID categoryId, Function<Category, Result<Product>> decision) {
        return categories
                .find(categoryId)
                .map(decision)
                .orElseGet(() -> {
                    var checks = new Checks();
                    checks.add("categoryId", GeneralErrors.UNKNOWN_REFERENCE);
                    return checks.refused();
                });
    }
}
