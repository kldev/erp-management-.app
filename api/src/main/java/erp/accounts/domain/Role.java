package erp.accounts.domain;

import erp.shared.domain.Checks;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** The database has the same list in a constraint. What a role may do is in RolePermissions. */
public enum Role {
    ADMINISTRATOR("administrator"),
    SALES("sales"),
    WAREHOUSE("warehouse"),
    PURCHASING("purchasing"),
    FINANCE("finance"),
    HR("hr");

    private final String code;

    Role(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static Optional<Role> of(String code) {
        return Arrays.stream(values()).filter(role -> role.code.equals(code)).findFirst();
    }

    /** An account has at least one role. */
    static Set<Role> check(Checks checks, String field, List<String> codes) {
        if (codes == null || codes.isEmpty()) {
            checks.add(field, AccountErrors.ROLE_REQUIRED);
            return Set.of();
        }
        var roles = EnumSet.noneOf(Role.class);
        for (int i = 0; i < codes.size(); i++) {
            var role = of(codes.get(i));
            if (role.isPresent()) {
                roles.add(role.get());
            } else {
                // The position tells the form which of the roles is wrong.
                checks.add(field + "[" + i + "]", AccountErrors.UNKNOWN_ROLE);
            }
        }
        return Collections.unmodifiableSet(roles);
    }
}
