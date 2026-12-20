package erp.shared.domain;

/** One invalid field, e.g. {@code lines[0].quantity}. */
public record FieldError(String field, String code) {}
