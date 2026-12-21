package erp.shared.adapter.web;

import erp.shared.domain.Refusal;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;

/**
 * Codes a module may answer with. Each module provides its own, and the API description lists them.
 */
public record RefusalCodes(List<String> values) {

    /** Reads the constants, so a new refusal cannot be missing from the description. */
    public static RefusalCodes of(Class<?> errors) {
        return new RefusalCodes(
                Arrays.stream(errors.getFields())
                        .filter(field -> Modifier.isStatic(field.getModifiers()))
                        .map(RefusalCodes::code)
                        .toList());
    }

    private static String code(Field field) {
        try {
            return switch (field.get(null)) {
                case Refusal refusal -> refusal.code();
                case String code -> code;
                default -> throw new IllegalStateException("Not a refusal: " + field);
            };
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
