package erp.shared.domain;

/** Groups refusals without knowing HTTP. */
public enum RefusalKind {
    INVALID_DATA,
    NOT_SIGNED_IN,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT
}
