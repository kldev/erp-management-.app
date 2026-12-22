package erp;

import erp.catalog.CatalogRows;
import erp.sales.CustomerRows;
import erp.testing.DatabaseSupport;
import java.util.HashMap;
import java.util.UUID;
import org.springframework.boot.SpringApplication;

/**
 * The real application on an empty database in a container, for the tests of the screens. The
 * database disappears together with this program.
 */
public final class E2eApplication {

    private E2eApplication() {}

    public static void main(String[] args) {
        var settings = new HashMap<>(DatabaseSupport.settings());
        // Set by the test runner, which also signs in as this administrator.
        for (var name :
                new String[] {
                    "API_PORT",
                    "ERP_PUBLIC_ORIGIN",
                    "ERP_NBP_URL",
                    "ERP_VIES_URL",
                    "ERP_ADMIN_EMAIL",
                    "ERP_ADMIN_PASSWORD"
                }) {
            settings.put(name, System.getenv(name));
        }
        var arguments =
                settings.entrySet().stream()
                        .map(entry -> "--" + entry.getKey() + "=" + entry.getValue())
                        .toArray(String[]::new);
        SpringApplication.run(ErpApplication.class, arguments);
        addOverdueInvoice();
    }

    /** The API refuses to send an invoice whose due date has passed, so it is written here. */
    private static void addOverdueInvoice() {
        var customer = CustomerRows.addPerson("Zaległy Klient");
        var id = UUID.randomUUID();
        DatabaseSupport.ADMIN
                .sql(
                        """
                        insert into app.invoices (id, customer_id, delivery_country, currency,
                            due_date, net_total, vat_total, gross_total, created_by)
                        values (?, ?, 'PL', 'PLN', '2020-01-16', 100, 23, 123, ?)
                        """)
                .params(id, customer, CatalogRows.SYSTEM)
                .update();
        DatabaseSupport.ADMIN
                .sql(
                        """
                        insert into app.invoice_lines (invoice_id, position, name, vat_category,
                            quantity, unit_price, discount, net, vat_rate, vat_country, tax_basis,
                            vat, gross)
                        values (?, 1, 'Montaż', 'standard', 1, 100, 0, 100, 23, 'PL', 'domestic',
                            23, 123)
                        """)
                .param(id)
                .update();
        DatabaseSupport.ADMIN
                .sql(
                        """
                        update app.invoices set status = 'sent', number = 'INV-2020-00001',
                            issue_date = '2020-01-02', buyer_kind = 'person',
                            buyer_name = 'Zaległy Klient', buyer_street = 'Długa 1',
                            buyer_postal_code = '30-001', buyer_city = 'Kraków',
                            buyer_country = 'PL'
                        where id = ?
                        """)
                .param(id)
                .update();
    }
}
