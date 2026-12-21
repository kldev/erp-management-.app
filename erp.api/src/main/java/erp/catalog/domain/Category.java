package erp.catalog.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import erp.shared.domain.Versioned;
import java.util.UUID;

/** A group of products. It is never deleted, because products and documents point at it. */
public record Category(UUID id, String name, boolean active, long version) implements Versioned {

    public static final int MAX_NAME = 100;

    /** The result is valid only when no check failed. */
    public static String checkName(Checks checks, String name) {
        return checks.text("name", name, MAX_NAME);
    }

    public Result<Category> rename(String newName) {
        return Result.ok(new Category(id, newName, active, version));
    }

    public Result<Category> activate() {
        return Result.ok(new Category(id, name, true, version));
    }

    /** Its products stay as they are. */
    public Result<Category> deactivate() {
        return Result.ok(new Category(id, name, false, version));
    }
}
