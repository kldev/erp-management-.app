package erp.shared.domain;

/** Refusals common to all modules. */
public final class GeneralErrors {

    public static final Refusal NOT_FOUND = Refusal.of("general.not_found", RefusalKind.NOT_FOUND);
    public static final Refusal STALE_VERSION =
            Refusal.of("general.stale_version", RefusalKind.CONFLICT);

    public static final String REQUIRED = "general.required";
    public static final String TOO_LONG = "general.too_long";
    public static final String INVALID_FORMAT = "general.invalid_format";
    public static final String OUT_OF_RANGE = "general.out_of_range";

    private GeneralErrors() {}
}
