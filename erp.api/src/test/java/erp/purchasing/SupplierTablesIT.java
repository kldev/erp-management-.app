package erp.purchasing;

import static erp.catalog.CatalogRows.SYSTEM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.sales.CustomerRows;
import erp.testing.DatabaseSupport;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** What suppliers expect from the database itself, without the application in between. */
class SupplierTablesIT extends DatabaseSupport {

    record Change(String operation, String changes) {}

    /** The user of the application, who may only call the procedures. */
    private static final JdbcClient APP =
            JdbcClient.create(
                    new DriverManagerDataSource(
                            URL + "?options=-c%20erp.actor_id=" + SYSTEM, "erp_app", "test"));

    /** One value of every part is different, so a procedure that touches another part fails. */
    @Test
    void eachProcedureChangesOnlyItsPart() {
        var light = create("Światło", "PL", "1234563218");
        assertThat(listed()).isEqualTo("Światło|PL1234563218|||Jasna 5|40-001|Katowice|PL|t|1");

        assertThat(change("details(?, ?, 'Licht', 'DE', '123456789')", light, 1)).isEqualTo(2);
        assertThat(listed()).isEqualTo("Licht|DE123456789|||Jasna 5|40-001|Katowice|PL|t|2");
        assertThat(change("email(?, ?, 'a@example.com')", light, 2)).isEqualTo(3);
        assertThat(change("phone(?, ?, '123')", light, 3)).isEqualTo(4);
        assertThat(listed())
                .isEqualTo("Licht|DE123456789|a@example.com|123|Jasna 5|40-001|Katowice|PL|t|4");
        assertThat(change("address(?, ?, 'Hauptstr. 1', '10115', 'Berlin', 'DE')", light, 4))
                .isEqualTo(5);
        assertThat(setActive(light, 5, false)).isEqualTo(6);
        assertThat(listed())
                .isEqualTo("Licht|DE123456789|a@example.com|123|Hauptstr. 1|10115|Berlin|DE|f|6");

        assertThat(changesOf(light))
                .extracting(Change::operation)
                .containsExactly("insert", "update", "update", "update", "update", "update");
        assertThat(changesOf(light).get(2).changes())
                .isEqualTo("{\"email\": {\"new\": \"a@example.com\", \"old\": \"\"}}");
    }

    @Test
    void everyChangeNeedsTheCurrentVersion() {
        var light = create("Światło", "PL", "1234563218");
        setActive(light, 1, false);

        assertStale(() -> change("details(?, ?, 'Licht', 'DE', '123456789')", light, 1));
        assertStale(() -> change("email(?, ?, 'a@example.com')", light, 1));
        assertStale(() -> change("phone(?, ?, '123')", light, 1));
        assertStale(() -> change("address(?, ?, 'X', 'X', 'X', 'DE')", light, 1));
        assertStale(() -> setActive(light, 1, true));
        assertThat(listed()).isEqualTo("Światło|PL1234563218|||Jasna 5|40-001|Katowice|PL|f|2");
    }

    @Test
    void aTaxNumberBelongsToOneSupplierAlsoAnInactiveOne() {
        // The same company may buy from us too.
        CustomerRows.addCompany("Światło", "PL", "1234563218");
        setActive(create("Światło", "PL", "1234563218"), 1, false);

        assertThatThrownBy(() -> create("Inne światło", "PL", "1234563218"))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("ux_supplier_tax_number");
        // The same digits in another country are another number.
        create("Svetlo", "SK", "1234563218");
    }

    /** A new column without its place in the history fails here. */
    @Test
    void historyKnowsEveryColumnWithData() {
        create("Światło", "PL", "1234563218");

        var columns =
                ADMIN.sql(
                                """
                                select column_name from information_schema.columns
                                where table_schema = 'app' and table_name = 'suppliers'
                                  and column_name not in ('id', 'version', 'created_at', 'created_by')
                                """)
                        .query(String.class)
                        .list();
        assertThat(
                        ADMIN.sql(
                                        "select jsonb_object_keys(changes) from audit.change_log"
                                                + " where table_name = 'suppliers'")
                                .query(String.class)
                                .list())
                .containsExactlyInAnyOrderElementsOf(columns);
    }

    private static UUID create(String name, String taxCountry, String taxNumber) {
        var id = UUID.randomUUID();
        APP.sql(
                        "call app.supplier_create(?, ?, ?, ?, '', '', 'Jasna 5', '40-001',"
                                + " 'Katowice', 'PL')")
                .params(id, name, taxCountry, taxNumber)
                .update();
        return id;
    }

    /** The text is the end of the name of the procedure with its parameters. */
    private static long change(String procedure, UUID id, long version) {
        return APP.sql("call app.supplier_change_" + procedure)
                .params(id, version)
                .query(Long.class)
                .single();
    }

    private static void assertStale(ThrowingCallable call) {
        assertThatThrownBy(call)
                .rootCause()
                .isInstanceOfSatisfying(
                        SQLException.class,
                        cause -> assertThat(cause.getSQLState()).isEqualTo("ER002"));
    }

    private static String listed() {
        return ADMIN.sql(
                        """
                        select concat_ws('|', name, tax_id, email, phone, street, postal_code, city,
                                         country, active, version)
                        from app.supplier_list
                        """)
                .query(String.class)
                .single();
    }

    private static long setActive(UUID id, long version, boolean active) {
        return APP.sql("call app.supplier_set_active(?, ?, ?)")
                .params(id, version, active)
                .query(Long.class)
                .single();
    }

    private static List<Change> changesOf(UUID id) {
        return ADMIN.sql(
                        "select operation, changes::text from audit.change_log"
                                + " where table_name = 'suppliers' and row_id = ? order by id")
                .param(id)
                .query(Change.class)
                .list();
    }
}
