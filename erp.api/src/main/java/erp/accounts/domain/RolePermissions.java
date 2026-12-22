package erp.accounts.domain;

import static erp.accounts.domain.Role.ADMINISTRATOR;
import static erp.accounts.domain.Role.FINANCE;
import static erp.accounts.domain.Role.PURCHASING;
import static erp.accounts.domain.Role.SALES;
import static erp.accounts.domain.Role.WAREHOUSE;

import erp.shared.domain.Permission;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.stream.Collectors;

/** What each role may do. Several roles add up. */
public final class RolePermissions {

    private RolePermissions() {}

    public static Set<Permission> of(Collection<Role> roles) {
        return Arrays.stream(Permission.values())
                .filter(permission -> !Collections.disjoint(rolesWith(permission), roles))
                .collect(Collectors.toUnmodifiableSet());
    }

    /** Without a default, so a new permission does not compile until somebody gets it. */
    private static Set<Role> rolesWith(Permission permission) {
        return switch (permission) {
            case ACCOUNTS_MANAGE -> Set.of(ADMINISTRATOR);
            case CATALOG_READ -> Set.of(ADMINISTRATOR, SALES, WAREHOUSE, PURCHASING);
            case CATALOG_MANAGE -> Set.of(ADMINISTRATOR, WAREHOUSE);
            case STOCK_ADJUST -> Set.of(ADMINISTRATOR, WAREHOUSE);
            case CUSTOMERS_READ -> Set.of(ADMINISTRATOR, SALES, FINANCE);
            case CUSTOMERS_MANAGE -> Set.of(ADMINISTRATOR, SALES);
            case ORDERS_READ -> Set.of(ADMINISTRATOR, SALES, FINANCE);
            case ORDERS_MANAGE -> Set.of(ADMINISTRATOR, SALES);
            case INVOICES_READ -> Set.of(ADMINISTRATOR, SALES, FINANCE);
            case INVOICES_MANAGE -> Set.of(ADMINISTRATOR, FINANCE);
            case SUPPLIERS_MANAGE -> Set.of(ADMINISTRATOR, PURCHASING);
            case PURCHASES_READ -> Set.of(ADMINISTRATOR, WAREHOUSE, PURCHASING);
            case PURCHASES_MANAGE -> Set.of(ADMINISTRATOR, PURCHASING);
            case PURCHASES_APPROVE -> Set.of(ADMINISTRATOR, PURCHASING);
            case PURCHASES_RECEIVE -> Set.of(ADMINISTRATOR, WAREHOUSE);
            case REPORTS_READ -> Set.of(ADMINISTRATOR, FINANCE);
        };
    }
}
