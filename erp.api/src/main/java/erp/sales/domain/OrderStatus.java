package erp.sales.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import java.util.Arrays;
import java.util.Optional;

public enum OrderStatus {
    PENDING("pending"),
    SHIPPED("shipped"),
    DELIVERED("delivered"),
    CANCELLED("cancelled");

    private final String code;

    OrderStatus(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    /** Empty when the status is unknown, and then its error is already added. */
    public static Optional<OrderStatus> check(Checks checks, String field, String code) {
        var status = of(code);
        if (status.isEmpty()) {
            checks.add(field, GeneralErrors.INVALID_FORMAT);
        }
        return status;
    }

    public static Optional<OrderStatus> of(String code) {
        return Arrays.stream(values()).filter(status -> status.code.equals(code)).findFirst();
    }
}
