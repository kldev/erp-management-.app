package erp.shared.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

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

    /** Like a text, but made only of the allowed characters. */
    public String code(String field, String value, int maxLength, Pattern allowed) {
        var before = errors.size();
        var code = text(field, value, maxLength);
        if (errors.size() == before && !allowed.matcher(code).matches()) {
            add(field, GeneralErrors.INVALID_FORMAT);
        }
        return code;
    }

    /** May be missing, which is the same as empty, and may have many lines. */
    public String optionalLines(String field, String value, int maxLength) {
        if (value == null) {
            return "";
        }
        var text = value.strip().replace("\r\n", "\n");
        if (text.length() > maxLength) {
            add(field, GeneralErrors.TOO_LONG);
        } else if (text.chars()
                .anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\t')) {
            add(field, GeneralErrors.INVALID_FORMAT);
        }
        return text;
    }

    /** A whole number from zero to the limit. */
    public int count(String field, Integer value, int max) {
        if (value == null) {
            add(field, GeneralErrors.REQUIRED);
            return 0;
        }
        if (value < 0 || value > max) {
            add(field, GeneralErrors.OUT_OF_RANGE);
        }
        return value;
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
