package erp.shared.domain;

import java.util.regex.Pattern;

/** A postal address in any country. The street contains the number of the building. */
public record Address(String street, String postalCode, String city, CountryCode country) {

    public static final int MAX_STREET = 200;
    public static final int MAX_POSTAL_CODE = 20;
    public static final int MAX_CITY = 100;
    private static final Pattern POLISH_POSTAL_CODE = Pattern.compile("[0-9]{2}-[0-9]{3}");
    private static final Pattern ANY_POSTAL_CODE = Pattern.compile(".*");

    /** As it came in a request. */
    public record Input(String street, String postalCode, String city, String country) {}

    /** Every part has its own error. The result is valid only when no check failed. */
    public static Address check(Checks checks, String field, Input input) {
        var given = input == null ? new Input(null, null, null, null) : input;
        var street = checks.text(field + ".street", given.street(), MAX_STREET);
        // Only the Polish format is checked, so the codes of other countries are never refused.
        var postalCode =
                checks.code(
                        field + ".postalCode",
                        given.postalCode(),
                        MAX_POSTAL_CODE,
                        CountryCode.POLAND.value().equals(given.country())
                                ? POLISH_POSTAL_CODE
                                : ANY_POSTAL_CODE);
        var city = checks.text(field + ".city", given.city(), MAX_CITY);
        var country = CountryCode.check(checks, field + ".country", given.country());
        return new Address(street, postalCode, city, country.orElse(CountryCode.POLAND));
    }
}
