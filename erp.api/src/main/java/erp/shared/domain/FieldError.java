package erp.shared.domain;

/**
 * One field that caused a refusal, e.g. {@code lines[0].quantity}. The limit is the largest number
 * that would be accepted now. It is null unless the refusal depends on one that the caller cannot
 * know.
 */
public record FieldError(String field, String code, Integer limit) {

    public FieldError(String field, String code) {
        this(field, code, null);
    }
}
