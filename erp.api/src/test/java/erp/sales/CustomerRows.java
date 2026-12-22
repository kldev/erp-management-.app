package erp.sales;

import erp.catalog.CatalogRows;
import erp.testing.DatabaseSupport;
import java.util.UUID;

/** Customers written straight to the table, for tests about something else. */
public final class CustomerRows {

    private CustomerRows() {}

    public static UUID addCompany(String name, String taxCountry, String taxNumber) {
        return add("company", name, taxCountry, taxNumber);
    }

    public static UUID addPerson(String name) {
        return add("person", name, null, null);
    }

    private static UUID add(String kind, String name, String taxCountry, String taxNumber) {
        var id = UUID.randomUUID();
        DatabaseSupport.ADMIN
                .sql(
                        """
                        insert into app.customers (id, kind, name, tax_country, tax_number,
                            email, phone, street, postal_code, city, country, created_by)
                        values (?, ?, ?, ?, ?, '', '', 'Długa 1', '30-001', 'Kraków', 'PL', ?)
                        """)
                .params(id, kind, name, taxCountry, taxNumber, CatalogRows.SYSTEM)
                .update();
        return id;
    }
}
