package erp.accounts.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import java.nio.charset.StandardCharsets;

/** The shortest allowed length is a setting, because local work needs less than production. */
public record PasswordPolicy(int minCharacters) {

    /** BCrypt cannot use more, so a longer password would not be what it seems. */
    private static final int MAX_BYTES = 72;

    public void check(Checks checks, String field, String password) {
        if (password == null) {
            checks.add(field, GeneralErrors.REQUIRED);
        } else if (!accepts(password)) {
            checks.add(field, AccountErrors.WEAK_PASSWORD);
        }
    }

    public boolean accepts(String password) {
        return password.codePointCount(0, password.length()) >= minCharacters
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}
