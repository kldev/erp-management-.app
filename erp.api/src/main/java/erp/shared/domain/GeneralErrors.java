package erp.shared.domain;

/** Refusals common to all modules. */
public final class GeneralErrors {

    public static final Refusal NOT_SIGNED_IN =
            Refusal.of("general.not_signed_in", RefusalKind.NOT_SIGNED_IN);
    public static final Refusal NOT_ALLOWED =
            Refusal.of("general.not_allowed", RefusalKind.FORBIDDEN);
    public static final Refusal FOREIGN_ORIGIN =
            Refusal.of("general.foreign_origin", RefusalKind.FORBIDDEN);
    public static final Refusal NOT_FOUND = Refusal.of("general.not_found", RefusalKind.NOT_FOUND);
    public static final Refusal STALE_VERSION =
            Refusal.of("general.stale_version", RefusalKind.CONFLICT);

    /** There is no rate for today yet, so no document in another currency than PLN. */
    public static final Refusal EXCHANGE_RATE_MISSING =
            Refusal.of("tax.exchange_rate_missing", RefusalKind.CONFLICT);

    /** Code of the whole answer, with the fields listed next to it. */
    public static final String INVALID_DATA = "general.invalid_data";

    public static final String REQUIRED = "general.required";
    public static final String TOO_LONG = "general.too_long";
    public static final String INVALID_FORMAT = "general.invalid_format";
    public static final String OUT_OF_RANGE = "general.out_of_range";
    public static final String UNKNOWN_REFERENCE = "general.unknown_reference";
    public static final String UNKNOWN_COUNTRY = "general.unknown_country";
    public static final String INVALID_TAX_NUMBER = "general.invalid_tax_number";
    public static final String CURRENCY_NOT_SUPPORTED = "general.currency_not_supported";
    public static final String COUNTRY_NOT_SUPPORTED = "tax.country_not_supported";
    public static final String UNKNOWN_VAT_CATEGORY = "tax.unknown_category";

    private GeneralErrors() {}
}
