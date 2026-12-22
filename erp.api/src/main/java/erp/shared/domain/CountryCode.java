package erp.shared.domain;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** A country as two capital letters of ISO 3166-1, e.g. PL. */
public record CountryCode(String value) {

    private static final Set<String> KNOWN = Set.of(Locale.getISOCountries());

    private static final Set<String> EU =
            Set.of(
                    "AT", "BE", "BG", "CY", "CZ", "DE", "DK", "EE", "ES", "FI", "FR", "GR", "HR",
                    "HU", "IE", "IT", "LT", "LU", "LV", "MT", "NL", "PL", "PT", "RO", "SE", "SI",
                    "SK");

    public static final CountryCode POLAND = new CountryCode("PL");

    public CountryCode {
        if (!KNOWN.contains(value)) {
            throw new IllegalArgumentException("Unknown country: " + value);
        }
    }

    /** The whole country counts, also its parts where the VAT rules of the EU do not apply. */
    public boolean isInEu() {
        return EU.contains(value);
    }

    /** True for the countries where our 0% rate for companies is possible. */
    public boolean isInEuAbroad() {
        return isInEu() && !equals(POLAND);
    }

    /** In alphabetical order. */
    public static List<String> all() {
        return KNOWN.stream().sorted().toList();
    }

    /** Empty when the country is missing or unknown, and then its error is already added. */
    public static Optional<CountryCode> check(Checks checks, String field, String code) {
        if (code == null || code.isBlank()) {
            checks.add(field, GeneralErrors.REQUIRED);
            return Optional.empty();
        }
        if (!KNOWN.contains(code)) {
            checks.add(field, GeneralErrors.UNKNOWN_COUNTRY);
            return Optional.empty();
        }
        return Optional.of(new CountryCode(code));
    }
}
