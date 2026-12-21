package erp.shared.domain;

import static java.util.Map.entry;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The number under which a company settles its tax, without separators and the prefix of an EU
 * country, so one number is always written the same way.
 */
public record TaxNumber(CountryCode country, String number) {

    private static final Pattern SEPARATORS = Pattern.compile("[\\s\\p{Z}\\p{Pd}.]+");
    private static final Pattern OUTSIDE_EU = Pattern.compile("[A-Z0-9]{2,20}");
    private static final int[] POLISH_WEIGHTS = {6, 5, 7, 2, 3, 4, 5, 6, 7};

    /** Structures published by the European Commission for VIES, without the prefix. */
    private static final Map<String, Pattern> EU_FORMATS =
            Map.ofEntries(
                    format("AT", "U[0-9]{8}"),
                    format("BE", "[01][0-9]{9}"),
                    format("BG", "[0-9]{9,10}"),
                    format("CY", "[0-9]{8}[A-Z]"),
                    format("CZ", "[0-9]{8,10}"),
                    format("DE", "[0-9]{9}"),
                    format("DK", "[0-9]{8}"),
                    format("EE", "[0-9]{9}"),
                    // The first and the last character cannot both be digits.
                    format("ES", "[A-Z][0-9]{7}[A-Z0-9]|[0-9]{8}[A-Z]"),
                    format("FI", "[0-9]{8}"),
                    format("FR", "[A-Z0-9]{2}[0-9]{9}"),
                    format("GR", "[0-9]{9}"),
                    format("HR", "[0-9]{11}"),
                    format("HU", "[0-9]{8}"),
                    format("IE", "[0-9][A-Z0-9+*][0-9]{5}[A-Z]|[0-9]{7}[A-Z]{2}"),
                    format("IT", "[0-9]{11}"),
                    format("LT", "[0-9]{9}|[0-9]{12}"),
                    format("LU", "[0-9]{8}"),
                    format("LV", "[0-9]{11}"),
                    format("MT", "[0-9]{8}"),
                    format("NL", "[0-9]{9}B[0-9]{2}"),
                    format("PL", "[0-9]{10}"),
                    format("PT", "[0-9]{9}"),
                    format("RO", "[0-9]{2,10}"),
                    format("SE", "[0-9]{12}"),
                    format("SI", "[0-9]{8}"),
                    format("SK", "[0-9]{10}"));

    /** As it came in a request. */
    public record Input(String country, String number) {}

    /** The result is valid only when no check failed. */
    public static TaxNumber check(Checks checks, String field, Input input) {
        var given = input == null ? new Input(null, null) : input;
        var country = CountryCode.check(checks, field + ".country", given.country());
        var number = withoutSeparators(given.number());
        if (number.isEmpty()) {
            checks.add(field + ".number", GeneralErrors.REQUIRED);
        } else if (country.isPresent()) {
            // The format depends on the country, so without it there is nothing to compare with.
            number = withoutPrefix(country.get(), number);
            if (!isValid(country.get(), number)) {
                checks.add(field + ".number", GeneralErrors.INVALID_TAX_NUMBER);
            }
        }
        return new TaxNumber(country.orElse(CountryCode.POLAND), number);
    }

    /** The way a number is saved, so also the way to look for it. */
    public static String withoutSeparators(String text) {
        return text == null ? "" : SEPARATORS.matcher(text).replaceAll("").toUpperCase(Locale.ROOT);
    }

    /** Outside the EU the format is unknown, so the same letters could be a part of the number. */
    private static String withoutPrefix(CountryCode country, String number) {
        var format = EU_FORMATS.get(country.value());
        // Greece is the only country with a prefix other than its code.
        var prefix = country.value().equals("GR") ? "EL" : country.value();
        // A French number may itself begin with FR.
        return format != null && !format.matcher(number).matches() && number.startsWith(prefix)
                ? number.substring(prefix.length())
                : number;
    }

    private static boolean isValid(CountryCode country, String number) {
        return EU_FORMATS.getOrDefault(country.value(), OUTSIDE_EU).matcher(number).matches()
                && (!country.equals(CountryCode.POLAND) || hasPolishCheckDigit(number));
    }

    private static boolean hasPolishCheckDigit(String number) {
        var sum = 0;
        for (var i = 0; i < POLISH_WEIGHTS.length; i++) {
            sum += POLISH_WEIGHTS[i] * (number.charAt(i) - '0');
        }
        // The remainder 10 never equals a digit, and such numbers are not issued.
        return sum % 11 == number.charAt(POLISH_WEIGHTS.length) - '0';
    }

    private static Map.Entry<String, Pattern> format(String country, String format) {
        return entry(country, Pattern.compile(format));
    }
}
