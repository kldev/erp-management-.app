package erp.catalog.application;

import erp.catalog.domain.Category;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Service;

@Service
public class ChangeCategoryStatus {

    private final Categories categories;
    private final AggregateChange change;

    ChangeCategoryStatus(Categories categories, AggregateChange change) {
        this.categories = categories;
        this.change = change;
    }

    public Result<Long> activate(UUID id, Long version) {
        return apply(id, version, Category::activate);
    }

    public Result<Long> deactivate(UUID id, Long version) {
        return apply(id, version, Category::deactivate);
    }

    private Result<Long> apply(
            UUID id, Long version, Function<Category, Result<Category>> decision) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> categories.find(id),
                decision,
                category -> categories.saveStatus(category, version));
    }
}
