package erp.shared.domain;

import java.util.ArrayList;
import java.util.List;

/** Collects all the errors of one request, so the caller gets them at once. */
public final class Checks {

    private final List<FieldError> errors = new ArrayList<>();

    public void add(String field, String code) {
        errors.add(new FieldError(field, code));
    }

    public void required(String field, Object value) {
        if (value == null) {
            add(field, GeneralErrors.REQUIRED);
        }
    }

    /**
     * Returns the text without surrounding spaces. The result is valid only when nothing failed.
     */
    public String text(String field, String value, int maxLength) {
        if (value == null || value.isBlank()) {
            add(field, GeneralErrors.REQUIRED);
            return "";
        }
        var text = value.strip();
        if (text.length() > maxLength) {
            add(field, GeneralErrors.TOO_LONG);
        } else if (text.chars().anyMatch(Character::isISOControl)) {
            add(field, GeneralErrors.INVALID_FORMAT);
        }
        return text;
    }

    public List<FieldError> errors() {
        return List.copyOf(errors);
    }

    public boolean failed() {
        return !errors.isEmpty();
    }

    public <T> Result<T> refused() {
        return Result.refused(Refusal.invalidData(errors));
    }
}
