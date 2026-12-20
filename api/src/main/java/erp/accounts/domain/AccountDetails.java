package erp.accounts.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Checked data of an account, as given by an administrator. */
public record AccountDetails(String email, String name) {

    private static final int MAX_EMAIL = 254;
    private static final int MAX_NAME = 200;
    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");

    /** The result is valid only when no check failed. */
    public static AccountDetails check(Checks checks, String email, String name) {
        var checkedEmail = checks.text("email", email, MAX_EMAIL);
        if (!checkedEmail.isEmpty()
                && checkedEmail.length() <= MAX_EMAIL
                && !EMAIL.matcher(checkedEmail).matches()) {
            checks.add("email", GeneralErrors.INVALID_FORMAT);
        }
        return new AccountDetails(checkedEmail, checks.text("name", name, MAX_NAME));
    }

    /** The result is valid only when no check failed. */
    public static Set<Role> checkRoles(Checks checks, List<String> codes) {
        return Role.check(checks, "roles", codes);
    }
}
