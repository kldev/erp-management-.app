package erp.invoicing;

import static erp.catalog.CatalogRows.SYSTEM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.sales.CustomerRows;
import erp.testing.DatabaseSupport;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** What invoices expect from the database itself, without the application in between. */
class InvoiceTablesIT extends DatabaseSupport {

    /** The same user as in the application. */
    private static final JdbcClient APP =
            JdbcClient.create(
                    new DriverManagerDataSource(
                            URL + "?options=-c%20erp.actor_id=" + SYSTEM, "erp_app", "test"));

    private static final JdbcClient READER =
            JdbcClient.create(new DriverManagerDataSource(URL, "erp_reader", "test"));

    private static final LocalDate DAY = LocalDate.of(2026, 10, 9);
    private static final LocalDate DUE = LocalDate.of(2026, 10, 23);

    private static final String LINE =
            """
            {"sku": "LMP-001", "name": "Lampa", "vat_category": "standard", "quantity": 30,\
             "unit_price": 129.99, "discount": 10, "net": 3509.73, "vat_rate": 23,\
             "vat_country": "PL", "tax_basis": "domestic", "vat": 807.24, "gross": 4316.97}\
            """;

    record Sent(long version, String number) {}

    record Change(String operation, String changes) {}

    private UUID customer;

    @BeforeEach
    void addCustomer() {
        customer = CustomerRows.addPerson("Jan Nowak");
    }

    @Test
    void aDraftShowsTheCurrentCustomerAndASentInvoiceItsCopy() {
        var invoice = create(null);
        assertThat(listed()).isEqualTo("draft|person|Jan Nowak|Długa 1|3509.73|4316.97|1|System");

        ADMIN.sql("update app.customers set name = 'Jan Kowalski'").update();
        assertThat(listed()).startsWith("draft|person|Jan Kowalski|");

        assertThat(send(invoice, 1, DAY)).isEqualTo(new Sent(2, "INV-2026-00001"));
        // Now the customer is a company, and its tax number must not appear next to the old name.
        ADMIN.sql(
                        "update app.customers set kind = 'company', name = 'Kowalski',"
                                + " tax_country = 'PL', tax_number = '0001000114'")
                .update();
        assertThat(listed())
                .isEqualTo(
                        "INV-2026-00001|sent|person|Anna Nowak|Krótka 2|3509.73|4316.97|2|System");
    }

    @Test
    void aChangeReplacesAllLines() {
        var invoice = create(null);
        var other = LINE.replace("\"LMP-001\"", "null").replace("Lampa", "Montaż");

        assertThat(change(invoice, 1, other, LINE)).isEqualTo(2);
        assertThat(lines(invoice)).containsExactly("1||Montaż|23.00", "2|LMP-001|Lampa|23.00");
        assertThat(change(invoice, 2, LINE)).isEqualTo(3);
        assertThat(lines(invoice)).containsExactly("1|LMP-001|Lampa|23.00");
    }

    @Test
    void theYearOfTheNumberIsTheOneOfTheIssueDate() {
        var lastDay = LocalDate.of(2026, 12, 31);
        var drafts = List.of(create(null), create(null), create(null));
        ADMIN.sql("update app.invoices set due_date = '2027-02-01'").update();

        assertThat(send(drafts.get(0), 1, lastDay).number()).isEqualTo("INV-2026-00001");
        assertThat(send(drafts.get(1), 1, lastDay.plusDays(1)).number())
                .isEqualTo("INV-2027-00001");
        assertThat(send(drafts.get(2), 1, lastDay).number()).isEqualTo("INV-2026-00002");
    }

    @Test
    void aDeletedDraftAndARefusedSendingLeaveNoGap() {
        send(create(null), 1, DAY);
        var draft = create(null);
        assertStale(() -> send(draft, 7, DAY));
        // The counter has already moved when the last check fails, and goes back.
        assertThatThrownBy(() -> send(draft, 1, DUE.plusDays(1)))
                .hasMessageContaining("ck_invoice_due_date");
        APP.sql("call app.invoice_delete(?, 1)").param(draft).update();

        assertThat(send(create(null), 1, DAY).number()).isEqualTo("INV-2026-00002");
        assertThat(lines(draft)).isEmpty();
    }

    @Test
    void anOrderHasOneActiveInvoiceAndAnyNumberOfCancelledOnes() {
        var order = addOrder();
        var first = create(order);

        assertThatThrownBy(() -> create(order))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("ux_invoice_active_order");
        move("cancel", first, 1);
        var second = create(order);
        send(second, 1, DAY);
        move("cancel", second, 2);
        create(order);
        assertThat(ADMIN.sql("select count(*) from app.invoices").query(Integer.class).single())
                .isEqualTo(3);
    }

    @Test
    void anInvoicedOrderHasOnlyANewVersion() {
        var order = addOrder();

        assertThat(APP.sql("call app.order_invoiced(?, 1)").param(order).query(Long.class).single())
                .isEqualTo(2);
        assertStale(() ->
                APP.sql("call app.order_invoiced(?, 1)").param(order).query(Long.class).single());
        assertThat(history("orders", order)).hasSize(1);
    }

    @Test
    void movesSaveTheirTimesAndKeepTheNumber() {
        var paid = create(null);
        send(paid, 1, DAY);
        assertThat(move("pay", paid, 2)).isEqualTo(3);
        var cancelled = create(null);
        send(cancelled, 1, DAY);
        assertThat(move("cancel", cancelled, 2)).isEqualTo(3);

        assertThat(
                        READER.sql(
                                        "select concat_ws('|', number, status, paid_at is not null,"
                                                + " cancelled_at is not null) from app.invoice_list"
                                                + " order by number")
                                .query(String.class)
                                .list())
                .containsExactly("INV-2026-00001|paid|t|f", "INV-2026-00002|cancelled|f|t");
    }

    @Test
    void everyChangeNeedsTheCurrentVersion() {
        var invoice = create(null);

        assertStale(() -> change(invoice, 2, LINE));
        assertStale(() -> move("pay", invoice, 2));
        assertStale(() -> move("cancel", invoice, 2));
        assertStale(() -> APP.sql("call app.invoice_delete(?, 2)").param(invoice).update());
        assertThat(lines(invoice)).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource({"0, false", "-1, true"})
    void anInvoiceIsOverdueTheDayAfterItsDueDate(int days, boolean overdue) {
        var today =
                ADMIN.sql("select (now() at time zone 'Europe/Warsaw')::date")
                        .query(LocalDate.class)
                        .single();
        var invoice = create(null);
        ADMIN.sql("update app.invoices set due_date = ?").param(today.plusDays(days)).update();
        assertThat(isOverdue()).isFalse();

        send(invoice, 1, today.minusDays(10));
        assertThat(isOverdue()).isEqualTo(overdue);

        move("pay", invoice, 2);
        assertThat(isOverdue()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "update app.invoices set due_date = due_date + 1",
                "update app.invoices set buyer_name = 'X'",
                "update app.invoices set number = 'INV-2026-00009'",
                "update app.invoices set issue_date = null",
                "delete from app.invoices",
                "update app.invoice_lines set vat_rate = 8",
                "delete from app.invoice_lines",
                "insert into app.invoice_lines select invoice_id, 2, sku, name, vat_category,"
                        + " quantity, unit_price, discount, net, vat_rate, vat_country, tax_basis,"
                        + " vat, gross from app.invoice_lines",
            })
    void aSentInvoiceNeverChanges(String change) {
        send(create(null), 1, DAY);

        assertThatThrownBy(() -> ADMIN.sql(change).update()).hasMessageContaining("Only ");
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "status = 'other'                                | ck_invoice_s",
                "status = 'sent'                                 | ck_invoice_sent",
                "status = 'paid', paid_at = now()                | ck_invoice_sent",
                "number = 'INV-2026-00009'                       | ck_invoice_sent",
                "status = 'cancelled'                            | ck_invoice_status",
                "paid_at = now()                                 | ck_invoice_status",
                "buyer_tax_country = 'PL', buyer_tax_number = '1' | ck_invoice_buyer_tax_number",
                "gross_total = 1                                 | ck_invoice_gross",
            })
    void aDraftWithPartsOfASentInvoiceIsStopped(String change, String constraint) {
        create(null);

        assertThatThrownBy(() -> ADMIN.sql("update app.invoices set " + change).update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "\"quantity\": 0",
                "\"discount\": 100.01",
                "\"unit_price\": -1",
                "\"vat_category\": \"other\"",
                "\"tax_basis\": \"other\"",
                "\"vat_rate\": null",
                "\"gross\": 1",
            })
    void wrongLinesAreStopped(String field) {
        // The last of two equal keys counts.
        var wrong = LINE.strip().substring(0, LINE.strip().length() - 1) + ", " + field + "}";
        var invoice = create(null);

        assertThatThrownBy(() -> change(invoice, 1, wrong))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(lines(invoice)).containsExactly("1|LMP-001|Lampa|23.00");
    }

    @Test
    void theApplicationCannotReplaceLinesItself() {
        assertThatThrownBy(() ->
                        APP.sql("select app.replace_invoice_lines(?, '[]')")
                                .param(UUID.randomUUID())
                                .query()
                                .listOfRows())
                .hasMessageContaining("permission denied for function replace_invoice_lines");
    }

    @Test
    void historyKeepsWhatChanged() {
        var sent = create(null);
        send(sent, 1, DAY);
        var deleted = create(null);
        APP.sql("call app.invoice_delete(?, 1)").param(deleted).update();

        var changes = history("invoices", sent);
        assertThat(changes).extracting(Change::operation).containsExactly("insert", "update");
        assertThat(changes.get(1).changes())
                .contains("\"status\": {\"new\": \"sent\", \"old\": \"draft\"}")
                .contains("\"number\": {\"new\": \"INV-2026-00001\", \"old\": null}")
                .contains("Anna Nowak")
                .doesNotContain("version", "net_total");
        assertThat(history("invoices", deleted))
                .extracting(Change::operation)
                .containsExactly("insert", "delete");
    }

    /** A new column without its place in the history fails here. */
    @Test
    void historyKnowsEveryColumnWithData() {
        var known =
                ADMIN.sql("select pg_get_functiondef('audit.log_invoice'::regproc)")
                        .query(String.class)
                        .single();
        var columns =
                ADMIN.sql(
                                """
                                select column_name from information_schema.columns
                                where table_schema = 'app' and table_name = 'invoices'
                                  and column_name not in
                                      ('id', 'version', 'created_at', 'created_by')
                                """)
                        .query(String.class)
                        .list();

        assertThat(columns).isNotEmpty().allSatisfy(c -> assertThat(known).contains("new." + c));
    }

    private UUID create(UUID order) {
        var id = UUID.randomUUID();
        APP.sql(
                        """
                        call app.invoice_create(?, ?, ?, 'PL', ?, 'PLN', 3509.73, 807.24, 4316.97,
                            ?::jsonb)
                        """)
                .params(id, order, customer, DUE, "[" + LINE + "]")
                .update();
        return id;
    }

    private long change(UUID invoice, long version, String... lines) {
        return APP.sql(
                        """
                        call app.invoice_change(?, ?, ?, 'PLN', 3509.73, 807.24, 4316.97, ?::jsonb, ?)
                        """)
                .params(invoice, customer, DUE, List.of(lines).toString(), version)
                .query(Long.class)
                .single();
    }

    /** To a person whose name differs from the customer, so the source of the data is visible. */
    private static Sent send(UUID invoice, long version, LocalDate day) {
        return APP.sql(
                        """
                        call app.invoice_send(?, ?, 'person', 'Anna Nowak', null, null,
                            'Krótka 2', '30-002', 'Kraków', 'PL', null, null, null,
                            3509.73, 807.24, 4316.97,
                            ?::jsonb, ?, null)
                        """)
                .params(invoice, day, "[" + LINE + "]", version)
                .query((row, _) -> new Sent(row.getLong(1), row.getString(2)))
                .single();
    }

    private static long move(String procedure, UUID invoice, long version) {
        return APP.sql("call app.invoice_" + procedure + "(?, ?)")
                .params(invoice, version)
                .query(Long.class)
                .single();
    }

    private UUID addOrder() {
        return ADMIN.sql(
                        """
                        insert into app.orders (id, number, request_key, customer_id, pickup, street,
                            postal_code, city, country, currency, net_total, created_by)
                        values (gen_random_uuid(), 'SO-2026-00001', gen_random_uuid(), ?, false,
                            'Długa 1', '30-001', 'Kraków', 'PL', 'PLN', 3509.73, ?)
                        returning id
                        """)
                .params(customer, SYSTEM)
                .query(UUID.class)
                .single();
    }

    private static String listed() {
        return READER.sql(
                        "select concat_ws('|', number, status, buyer_kind, buyer_name,"
                                + " buyer_tax_number, buyer_street, net_total, gross_total,"
                                + " version, created_by_name) from app.invoice_list")
                .query(String.class)
                .single();
    }

    private static List<String> lines(UUID invoice) {
        return READER.sql(
                        "select position || '|' || coalesce(sku, '') || '|' || name || '|' || vat_rate"
                                + " from app.invoice_line_list where invoice_id = ?"
                                + " order by position")
                .param(invoice)
                .query(String.class)
                .list();
    }

    private static boolean isOverdue() {
        return READER.sql("select overdue from app.invoice_list").query(Boolean.class).single();
    }

    private static List<Change> history(String table, UUID row) {
        return ADMIN.sql(
                        "select operation, changes::text from audit.change_log"
                                + " where table_name = ? and row_id = ? order by id")
                .params(table, row)
                .query(Change.class)
                .list();
    }

    private static void assertStale(ThrowingCallable call) {
        assertThatThrownBy(call)
                .rootCause()
                .isInstanceOfSatisfying(
                        SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo("ER002"));
    }
}
