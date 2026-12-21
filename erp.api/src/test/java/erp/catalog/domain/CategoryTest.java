package erp.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Checks;
import erp.shared.domain.FieldError;
import erp.shared.domain.Result;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CategoryTest {

    private final Category lamps = category("Lamps", true);

    @Test
    void renamingAndChangingTheStatus() {
        assertThat(lamps.rename("Lights")).isEqualTo(Result.ok(category("Lights", true)));
        assertThat(lamps.deactivate()).isEqualTo(Result.ok(category("Lamps", false)));
        assertThat(category("Lamps", false).activate()).isEqualTo(Result.ok(lamps));
    }

    @Test
    void repetitionChangesNothing() {
        assertThat(lamps.rename("Lamps")).isEqualTo(Result.ok(lamps));
        assertThat(lamps.activate()).isEqualTo(Result.ok(lamps));
    }

    @Test
    void theNameIsTrimmedRequiredAndLimited() {
        var checks = new Checks();
        assertThat(Category.checkName(checks, " Łódki ")).isEqualTo("Łódki");
        Category.checkName(checks, "a".repeat(100));
        assertThat(checks.failed()).isFalse();

        Category.checkName(checks, " ");
        Category.checkName(checks, "a".repeat(101));
        assertThat(checks.errors())
                .containsExactly(
                        new FieldError("name", "general.required"),
                        new FieldError("name", "general.too_long"));
    }

    private static Category category(String name, boolean active) {
        return new Category(new UUID(0, 1), name, active, 3);
    }
}
