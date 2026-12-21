package erp.catalog.application;

import erp.catalog.domain.Category;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import erp.shared.domain.Uuid7;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class CreateCategory {

    private final Categories categories;
    private final WriteSession writeSession;

    CreateCategory(Categories categories, WriteSession writeSession) {
        this.categories = categories;
        this.writeSession = writeSession;
    }

    /** Returns the identifier of the new category. Its version is 1. */
    public Result<UUID> handle(String name) {
        var checks = new Checks();
        var checkedName = Category.checkName(checks, name);
        if (checks.failed()) {
            return checks.refused();
        }
        var id = Uuid7.create();
        return Result.ok(
                writeSession.execute(() -> {
                    categories.create(id, checkedName);
                    return id;
                }));
    }
}
