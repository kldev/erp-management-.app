package erp.accounts.adapter.db;

import erp.accounts.domain.Role;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

final class RoleCodes {

    private RoleCodes() {}

    /** Fails on an unknown code: the database allows only the known ones. */
    static Set<Role> toRoles(String[] codes) {
        return Arrays.stream(codes)
                .map(code -> Role.of(code).orElseThrow())
                .collect(Collectors.toUnmodifiableSet());
    }
}
