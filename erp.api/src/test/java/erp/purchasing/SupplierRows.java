package erp.purchasing;

import static erp.catalog.CatalogRows.SYSTEM;

import erp.testing.DatabaseSupport;
import java.util.UUID;

/** Suppliers written straight to the table, for tests about something else. */
public final class SupplierRows {

    private SupplierRows() {}

    /** From Poland, active and without a contact. */
    public static UUID addSupplier(String name, String taxNumber) {
        var id = UUID.randomUUID();
        DatabaseSupport.ADMIN
                .sql(
                        """
                        insert into app.suppliers (id, name, tax_country, tax_number, email, phone,
                            street, postal_code, city, country, created_by)
                        values (?, ?, 'PL', ?, '', '', 'Jasna 5', '40-001', 'Katowice', 'PL', ?)
                        """)
                .params(id, name, taxNumber, SYSTEM)
                .update();
        return id;
    }
}
