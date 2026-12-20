package erp.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ResultTest {

    @Test
    void switchCoversBothOutcomesWithoutADefault() {
        assertThat(describe(Result.ok(5))).isEqualTo("value 5");
        assertThat(describe(Result.refused(GeneralErrors.NOT_FOUND)))
                .isEqualTo("refused general.not_found");
    }

    @Test
    void emptyOutcomeIsABug() {
        assertThatNullPointerException().isThrownBy(() -> Result.ok(null));
        assertThatNullPointerException().isThrownBy(() -> Result.refused(null));
    }

    @Test
    void refusalKeepsItsOwnCopyOfErrors() {
        var errors = new ArrayList<>(List.of(new FieldError("number", GeneralErrors.REQUIRED)));
        var refusal = Refusal.invalidData(errors);
        errors.clear();

        assertThat(refusal.errors()).hasSize(1);
    }

    private static String describe(Result<Integer> result) {
        return switch (result) {
            case Result.Ok<Integer>(var value) -> "value " + value;
            case Result.Refused<Integer>(var refusal) -> "refused " + refusal.code();
        };
    }
}
