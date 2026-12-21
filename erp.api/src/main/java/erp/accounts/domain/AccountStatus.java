package erp.accounts.domain;

import java.util.Arrays;
import java.util.Optional;

public enum AccountStatus {
    ACTIVE("active"),
    BLOCKED("blocked");

    private final String code;

    AccountStatus(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static Optional<AccountStatus> of(String code) {
        return Arrays.stream(values()).filter(status -> status.code.equals(code)).findFirst();
    }
}
