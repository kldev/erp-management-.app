package erp.inventory.domain;

import java.util.Arrays;
import java.util.Optional;

/** Why the stock has changed. The database has the same list in a constraint. */
public enum MovementType {
    RECEIPT("receipt"),
    ISSUE("issue"),
    RETURN("return"),
    ADJUSTMENT("adjustment");

    private final String code;

    MovementType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static Optional<MovementType> of(String code) {
        return Arrays.stream(values()).filter(type -> type.code.equals(code)).findFirst();
    }
}
