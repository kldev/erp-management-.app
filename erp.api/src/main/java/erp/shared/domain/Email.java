package erp.shared.domain;

import java.util.regex.Pattern;

/** The shape of an e-mail address. Only a message sent to it could tell whether it exists. */
public final class Email {

    public static final int MAX_LENGTH = 254;
    private static final Pattern SHAPE = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");

    private Email() {}

    /** The result is valid only when no check failed. */
    public static String check(Checks checks, String field, String value) {
        return checks.code(field, value, MAX_LENGTH, SHAPE);
    }

    /** Nothing given is an empty text. The result is valid only when no check failed. */
    public static String checkOptional(Checks checks, String field, String value) {
        return value == null || value.isBlank() ? "" : check(checks, field, value);
    }
}
