package erp.shared.domain;

/** What an endpoint can require. Which role gives it is decided by the accounts module. */
public enum Permission {
    ACCOUNTS_MANAGE("accounts.manage"),
    CATALOG_READ("catalog.read"),
    CATALOG_MANAGE("catalog.manage"),
    STOCK_ADJUST("stock.adjust"),
    CUSTOMERS_READ("customers.read"),
    CUSTOMERS_MANAGE("customers.manage"),
    ORDERS_READ("orders.read"),
    ORDERS_MANAGE("orders.manage"),
    INVOICES_READ("invoices.read"),
    INVOICES_MANAGE("invoices.manage"),
    SUPPLIERS_MANAGE("suppliers.manage"),
    PURCHASES_READ("purchases.read"),
    PURCHASES_MANAGE("purchases.manage"),
    PURCHASES_APPROVE("purchases.approve"),
    PURCHASES_RECEIVE("purchases.receive"),
    REPORTS_READ("reports.read");

    private final String code;

    Permission(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}
