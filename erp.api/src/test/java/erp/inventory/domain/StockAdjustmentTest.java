package erp.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Checks;
import erp.shared.domain.FieldError;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class StockAdjustmentTest {

    private final Checks checks = new Checks();

    @ParameterizedTest
    @ValueSource(ints = {-1_000_000, -1, 1, 1_000_000})
    void correctChange(int change) {
        assertThat(StockAdjustment.check(checks, change, " Broken "))
                .isEqualTo(new StockAdjustment(change, "Broken"));
        assertThat(checks.failed()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
        ", general.required",
        "0, general.out_of_range",
        "-1000001, general.out_of_range",
        "1000001, general.out_of_range",
        "-2147483648, general.out_of_range"
    })
    void wrongChange(Integer change, String code) {
        StockAdjustment.check(checks, change, "Broken");

        assertThat(checks.errors()).containsExactly(new FieldError("change", code));
    }

    @ParameterizedTest
    @CsvSource({
        ", stock.reason_required",
        "'  ', stock.reason_required",
        "'Broken\nin transport', general.invalid_format"
    })
    void wrongReason(String reason, String code) {
        StockAdjustment.check(checks, 1, reason);

        assertThat(checks.errors()).containsExactly(new FieldError("reason", code));
    }

    @Test
    void theReasonHasALimit() {
        StockAdjustment.check(checks, 1, "a".repeat(200));
        assertThat(checks.failed()).isFalse();

        StockAdjustment.check(checks, 1, "a".repeat(201));
        assertThat(checks.errors()).containsExactly(new FieldError("reason", "general.too_long"));
    }
}
