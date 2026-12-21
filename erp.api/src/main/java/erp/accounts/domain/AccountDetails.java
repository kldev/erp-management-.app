package erp.accounts.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.Email;
import java.util.List;
import java.util.Set;

/** Checked data of an account, as given by an administrator. */
public record AccountDetails(String email, String name) {

    public static final int MAX_NAME = 200;

    /** The result is valid only when no check failed. */
    public static AccountDetails check(Checks checks, String email, String name) {
        return new AccountDetails(
                Email.check(checks, "email", email), checks.text("name", name, MAX_NAME));
    }

    /** The result is valid only when no check failed. */
    public static Set<Role> checkRoles(Checks checks, List<String> codes) {
        return Role.check(checks, "roles", codes);
    }
}
