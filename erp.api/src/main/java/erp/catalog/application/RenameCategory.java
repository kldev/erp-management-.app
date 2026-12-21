package erp.catalog.application;

import erp.catalog.domain.Category;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class RenameCategory {

    private final Categories categories;
    private final AggregateChange change;

    RenameCategory(Categories categories, AggregateChange change) {
        this.categories = categories;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, String name) {
        var checks = new Checks();
        checks.required("version", version);
        var checkedName = Category.checkName(checks, name);
        return change.apply(
                checks,
                () -> categories.find(id),
                category -> category.rename(checkedName),
                category -> categories.saveName(category, version));
    }
}
