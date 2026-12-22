package erp.shared.domain;

import java.util.regex.Pattern;

/** A phone number as people write it. It is only read by people, so there is no single format. */
public final class Phone {

    public static final int MAX_LENGTH = 30;
    private static final Pattern SHAPE = Pattern.compile("[0-9 +()-]+");

    private Phone() {}

    /** Nothing given is an empty text. The result is valid only when no check failed. */
    public static String checkOptional(Checks checks, String field, String value) {
        return value == null || value.isBlank() ? "" : checks.code(field, value, MAX_LENGTH, SHAPE);
    }
}
