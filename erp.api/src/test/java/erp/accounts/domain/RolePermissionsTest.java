package erp.accounts.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Permission;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RolePermissionsTest {

    /** Written independently of the code, in the layout agreed with the business. */
    private static final String TABLE =
            """
            permission        | administrator | sales | warehouse | purchasing | finance | hr
            accounts.manage   | x             |       |           |            |         |
            catalog.read      | x             | x     | x         | x          |         |
            catalog.manage    | x             |       | x         |            |         |
            stock.adjust      | x             |       | x         |            |         |
            customers.read    | x             | x     |           |            | x       |
            customers.manage  | x             | x     |           |            |         |
            orders.read       | x             | x     |           |            | x       |
            orders.manage     | x             | x     |           |            |         |
            invoices.read     | x             | x     |           |            | x       |
            invoices.manage   | x             |       |           |            | x       |
            suppliers.manage  | x             |       |           | x          |         |
            purchases.read    | x             |       | x         | x          |         |
            purchases.manage  | x             |       |           | x          |         |
            purchases.approve | x             |       |           | x          |         |
            purchases.receive | x             |       | x         |            |         |
            reports.read      | x             |       |           |            | x       |
            """;

    @Test
    void everyRoleHasExactlyItsPermissions() {
        var rows = TABLE.lines().map(line -> line.split("\\|", -1)).toList();
        var roles = Arrays.stream(rows.getFirst()).skip(1).map(String::strip).toList();
        var expected = new HashMap<String, Set<String>>();
        for (var row : rows.subList(1, rows.size())) {
            for (int i = 0; i < roles.size(); i++) {
                if (row[i + 1].strip().equals("x")) {
                    expected.merge(
                            roles.get(i),
                            Set.of(row[0].strip()),
                            (a, b) -> {
                                var sum = new java.util.HashSet<>(a);
                                sum.addAll(b);
                                return sum;
                            });
                }
            }
        }

        assertThat(roles)
                .containsExactlyElementsOf(Arrays.stream(Role.values()).map(Role::code).toList());
        assertThat(rows).hasSize(Permission.values().length + 1);
        for (var role : Role.values()) {
            assertThat(RolePermissions.of(Set.of(role)).stream().map(Permission::code))
                    .as(role.code())
                    .containsExactlyInAnyOrderElementsOf(
                            expected.getOrDefault(role.code(), Set.of()));
        }
    }

    @Test
    void severalRolesAddUp() {
        assertThat(RolePermissions.of(List.of(Role.SALES, Role.WAREHOUSE)))
                .contains(Permission.ORDERS_MANAGE, Permission.STOCK_ADJUST)
                .doesNotContain(Permission.ACCOUNTS_MANAGE);
        assertThat(RolePermissions.of(Set.of())).isEmpty();
    }
}
