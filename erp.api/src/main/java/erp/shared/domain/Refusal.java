package erp.shared.domain;

import java.util.List;
import java.util.Objects;

/** Why an operation was refused. The code is part of the API and never changes its meaning. */
public record Refusal(String code, RefusalKind kind, List<FieldError> errors) {

    public Refusal {
        Objects.requireNonNull(code);
        Objects.requireNonNull(kind);
        errors = List.copyOf(errors);
    }

    public static Refusal of(String code, RefusalKind kind) {
        return new Refusal(code, kind, List.of());
    }

    /** The same refusal, with the fields that caused it. */
    public Refusal withErrors(List<FieldError> causes) {
        return new Refusal(code, kind, causes);
    }

    /** Invalid data is reported with all its errors at once. */
    public static Refusal invalidData(List<FieldError> errors) {
        return new Refusal(GeneralErrors.INVALID_DATA, RefusalKind.INVALID_DATA, errors);
    }
}
