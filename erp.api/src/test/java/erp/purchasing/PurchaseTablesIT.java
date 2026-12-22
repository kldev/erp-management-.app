package erp.purchasing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.catalog.CatalogRows;
import erp.testing.DatabaseSupport;
import java.sql.SQLException;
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

/** What purchases expect from the database itself, without the application in between. */
class PurchaseTablesIT extends DatabaseSupport {

    private static final UUID JAN = new UUID(0, 11);
    private static final UUID ADAM = new UUID(0, 12);
    private static final String DIGEST = "a".repeat(64);

    /** The same user as in the application, in the name of each person. */
    private static final JdbcClient AS_JAN = as(JAN);

    private static final JdbcClient AS_ADAM = as(ADAM);

    private static final JdbcClient READER =
            JdbcClient.create(new DriverManagerDataSource(URL, "erp_reader", "test"));

    record Change(String operation, String changes) {}

    private UUID supplier;
    private UUID lamp;
    private UUID chair;

    @BeforeEach
    void addData() {
        addPerson(JAN, "Jan Bielecki", "jan@example.com");
        addPerson(ADAM, "Adam Król", "adam@example.com");
        supplier = SupplierRows.addSupplier("Światło", "1234563218");
        var category = CatalogRows.addCategory("Other");
        lamp = CatalogRows.addProduct("LMP-001", "Lampa", category);
        chair = CatalogRows.addProduct("KRZ-001", "Krzesło", category);
    }

    @Test
    void theAuthorOfANewDraftIsTheOneWhoCreatedIt() {
        var purchase = create(UUID.randomUUID(), line(chair, 1), line(lamp, 100));

        assertThat(listed(purchase))
                .isEqualTo("PO-" + year() + "-00001|Światło|draft|Jan Bielecki|8080.00|1");
        assertThat(lines(purchase))
                .containsExactly("1|KRZ-001|Krzesło|1|80.00|t", "2|LMP-001|Lampa|100|8000.00|t");

        ADMIN.sql("update app.products set active = false, name = 'Nowa' where id = ?")
                .param(lamp)
                .update();
        assertThat(lines(purchase).getLast()).isEqualTo("2|LMP-001|Lampa|100|8000.00|f");
    }

    @Test
    void aChangeReplacesTheContentAndTheAuthor() {
        var other = SupplierRows.addSupplier("Meble", "0001000114");
        var purchase = create(UUID.randomUUID(), line(lamp, 100), line(chair, 1));

        assertThat(change(AS_ADAM, purchase, 1, other, line(chair, 2))).isEqualTo(2);

        assertThat(listed(purchase)).endsWith("|Meble|draft|Adam Król|160.00|2");
        assertThat(lines(purchase)).containsExactly("1|KRZ-001|Krzesło|2|160.00|t");
        assertThat(
                        ADMIN.sql("select created_by from app.purchase_orders")
                                .query(UUID.class)
                                .single())
                .isEqualTo(JAN);
    }

    @Test
    void movesSaveTheirTimesAndPeople() {
        var purchase = create(UUID.randomUUID(), line(lamp, 1));

        assertThat(move(AS_ADAM, "submit", purchase, 1)).isEqualTo(2);
        // Submitting does not make anybody the author.
        assertThat(listed(purchase)).endsWith("|submitted|Jan Bielecki|80.00|2");
        assertThat(move(AS_ADAM, "approve", purchase, 2)).isEqualTo(3);
        assertThat(move(AS_JAN, "receive", purchase, 3)).isEqualTo(4);

        assertThat(
                        READER.sql(
                                        """
                                        select concat_ws('|', status, submitted_at is not null, approved_by_name,
                                            approved_at is not null, received_by_name, received_at is not null,
                                            cancelled_at is not null)
                                        from app.purchase_order_list
                                        """)
                                .query(String.class)
                                .single())
                .isEqualTo("received|t|Adam Król|t|Jan Bielecki|t|f");
    }

    /** The times of the way it went stay. */
    @ParameterizedTest
    @CsvSource({"0, cancelled|f|f", "1, cancelled|t|f", "2, cancelled|t|t"})
    void aPurchaseIsCancelledFromEveryStatusBeforeTheReceipt(int moves, String expected) {
        var purchase = create(UUID.randomUUID(), line(lamp, 1));
        for (var i = 0; i < moves; i++) {
            move(AS_JAN, List.of("submit", "approve").get(i), purchase, i + 1);
        }

        move(AS_JAN, "cancel", purchase, moves + 1);

        assertThat(
                        ADMIN.sql(
                                        "select concat_ws('|', status, submitted_at is not null,"
                                                + " approved_at is not null) from app.purchase_orders")
                                .query(String.class)
                                .single())
                .isEqualTo(expected);
    }

    @Test
    void aKeyCountsForOnePersonAndIsFreeAgainAfterDeleting() {
        var key = UUID.randomUUID();
        var first = create(key, line(lamp, 1));

        assertThatThrownBy(() -> create(key, line(lamp, 1)))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("ux_purchase_order_request_key");
        create(AS_ADAM, key, line(lamp, 1));

        AS_JAN.sql("call app.purchase_order_delete(?, 1)").param(first).update();
        assertThat(lines(first)).isEmpty();
        // The refused one gave its number back, and the deleted one leaves a gap.
        assertThat(listed(create(key, line(lamp, 1)))).startsWith("PO-" + year() + "-00003|");
    }

    @Test
    void everyChangeNeedsTheCurrentVersion() {
        var purchase = create(UUID.randomUUID(), line(lamp, 1));

        assertStale(() -> change(AS_JAN, purchase, 2, supplier, line(chair, 1)));
        for (var move : List.of("submit", "approve", "receive", "cancel")) {
            assertStale(() -> move(AS_JAN, move, purchase, 2));
        }
        assertStale(
                () -> AS_JAN.sql("call app.purchase_order_delete(?, 2)").param(purchase).update());
        assertThat(listed(purchase)).endsWith("|draft|Jan Bielecki|80.00|1");
        assertThat(lines(purchase)).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "update app.purchase_orders set net_total = 1",
                "update app.purchase_orders set author_id = created_by, supplier_id = gen_random_uuid()",
                "update app.purchase_orders set author_id = '00000000-0000-0000-0000-00000000000c'",
                "delete from app.purchase_orders",
                "update app.purchase_order_lines set product_name = 'X'",
                "delete from app.purchase_order_lines",
                "insert into app.purchase_order_lines select purchase_order_id, 2,"
                        + " (select id from app.products where sku = 'KRZ-001'), 'KRZ-001', 'X',"
                        + " vat_category, quantity, unit_cost, net from app.purchase_order_lines",
            })
    void aSubmittedPurchaseNeverChanges(String change) {
        move(AS_JAN, "submit", create(UUID.randomUUID(), line(lamp, 1)), 1);

        assertThatThrownBy(() -> ADMIN.sql(change).update()).hasMessageContaining("Only ");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "number = 'PO-2026-00009'",
                "request_key = gen_random_uuid()",
                "request_digest = repeat('b', 64)",
            })
    void alsoADraftKeepsItsNumberAndKey(String change) {
        create(UUID.randomUUID(), line(lamp, 1));

        assertThatThrownBy(() -> ADMIN.sql("update app.purchase_orders set " + change).update())
                .hasMessageContaining("Only a new purchase");
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            quoteCharacter = '`',
            value = {
                "status = 'other'                                                | ck_purchase_order_status",
                "status = 'submitted'                                            | ck_purchase_order_status",
                "submitted_at = now()                                            | ck_purchase_order_status",
                "status = 'cancelled'                                            | ck_purchase_order_status",
                "status = 'approved', approved_at = now(), approved_by = author_id | ck_purchase_order_status",
                "status = 'received', submitted_at = now(), received_at = now(), received_by = author_id | ck_purchase_order_status",
                "status = 'cancelled', cancelled_at = now(), received_at = now(), received_by = author_id | ck_purchase_order_status",
                "status = 'cancelled', cancelled_at = now(), approved_at = now(), approved_by = author_id | ck_purchase_order_status",
                "status = 'approved', submitted_at = now(), approved_at = now()  | ck_purchase_order_approval",
                "approved_by = author_id                                         | ck_purchase_order_approval",
                "received_by = author_id                                         | ck_purchase_order_receipt",
            })
    void aStatusHasItsTimesAndPeople(String change, String constraint) {
        create(UUID.randomUUID(), line(lamp, 1));

        assertThatThrownBy(() -> ADMIN.sql("update app.purchase_orders set " + change).update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "\"quantity\": 0, \"net\": 0",
                "\"unit_cost\": -80, \"net\": -80",
                "\"vat_category\": \"other\"",
                "\"net\": 1",
            })
    void wrongLinesAreStopped(String fields) {
        // The last of two equal keys counts.
        var wrong = line(lamp, 1).replace("}", ", " + fields + "}");

        assertThatThrownBy(() -> create(UUID.randomUUID(), wrong))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> create(UUID.randomUUID(), line(lamp, 1), line(lamp, 2)))
                .hasMessageContaining("ux_purchase_order_line_product");
        assertThat(
                        ADMIN.sql("select count(*) from app.purchase_orders")
                                .query(Integer.class)
                                .single())
                .isZero();
    }

    @Test
    void theApplicationCannotReplaceLinesItself() {
        assertThatThrownBy(() ->
                        AS_JAN.sql("select app.replace_purchase_order_lines(?, '[]')")
                                .param(UUID.randomUUID())
                                .query()
                                .listOfRows())
                .hasMessageContaining("permission denied for function");
    }

    @Test
    void historyKeepsWhatChanged() {
        var purchase = create(UUID.randomUUID(), line(lamp, 1));
        change(AS_ADAM, purchase, 1, supplier, line(lamp, 2));
        move(AS_ADAM, "submit", purchase, 2);
        var deleted = create(UUID.randomUUID(), line(lamp, 1));
        AS_JAN.sql("call app.purchase_order_delete(?, 1)").param(deleted).update();

        var changes = history(purchase);
        assertThat(changes)
                .extracting(Change::operation)
                .containsExactly("insert", "update", "update");
        assertThat(changes.get(1).changes())
                .contains("\"net_total\": {\"new\": 160.00, \"old\": 80.00}")
                .contains("\"author_id\": {\"new\": \"" + ADAM + "\", \"old\": \"" + JAN + "\"}")
                .doesNotContain("version", "status");
        assertThat(changes.get(2).changes())
                .contains("\"status\": {\"new\": \"submitted\", \"old\": \"draft\"}");
        assertThat(history(deleted))
                .extracting(Change::operation)
                .containsExactly("insert", "delete");
    }

    /** A new column without its place in the history fails here. */
    @Test
    void historyKnowsEveryColumnWithData() {
        var known =
                ADMIN.sql("select pg_get_functiondef('audit.log_purchase_order'::regproc)")
                        .query(String.class)
                        .single();
        var columns =
                ADMIN.sql(
                                """
                                select column_name from information_schema.columns
                                where table_schema = 'app' and table_name = 'purchase_orders'
                                  and column_name not in ('id', 'version', 'created_at', 'created_by',
                                                          'request_key', 'request_digest')
                                """)
                        .query(String.class)
                        .list();

        assertThat(columns).isNotEmpty().allSatisfy(c -> assertThat(known).contains("new." + c));
    }

    private static JdbcClient as(UUID person) {
        return JdbcClient.create(
                new DriverManagerDataSource(
                        URL + "?options=-c%20erp.actor_id=" + person, "erp_app", "test"));
    }

    private static void addPerson(UUID id, String name, String email) {
        ADMIN.sql(
                        "insert into app.accounts (id, email, name, password_hash, must_change_password)"
                                + " values (?, ?, ?, '', false)")
                .params(id, email, name)
                .update();
    }

    /** One piece costs 80.00. */
    private static String line(UUID product, int quantity) {
        var sku =
                ADMIN.sql(
                                "select sku || '\", \"product_name\": \"' || name from app.products where id = ?")
                        .param(product)
                        .query(String.class)
                        .single();
        return """
        {"product_id": "%s", "sku": "%s", "vat_category": "standard",\
         "quantity": %d, "unit_cost": 80.00, "net": %d.00}\
        """
                .formatted(product, sku, quantity, quantity * 80);
    }

    private UUID create(UUID key, String... lines) {
        return create(AS_JAN, key, lines);
    }

    private UUID create(JdbcClient person, UUID key, String... lines) {
        var id = UUID.randomUUID();
        person.sql("call app.purchase_order_create(?, ?, ?, ?, 'PLN', ?, ?::jsonb, null)")
                .params(id, key, DIGEST, supplier, total(lines), List.of(lines).toString())
                .query(String.class)
                .single();
        return id;
    }

    private static long change(
            JdbcClient person, UUID purchase, long version, UUID supplier, String... lines) {
        return person.sql("call app.purchase_order_change(?, ?, 'PLN', ?, ?::jsonb, ?)")
                .params(purchase, supplier, total(lines), List.of(lines).toString(), version)
                .query(Long.class)
                .single();
    }

    private static int total(String... lines) {
        return ADMIN.sql(
                        "select sum((line ->> 'quantity')::int) * 80 from jsonb_array_elements(?::jsonb) line")
                .param(List.of(lines).toString())
                .query(Integer.class)
                .single();
    }

    private static long move(JdbcClient person, String procedure, UUID purchase, long version) {
        var rate = procedure.equals("submit") ? "null, null, null, " : "";
        return person.sql("call app.purchase_order_" + procedure + "(?, " + rate + "?)")
                .params(purchase, version)
                .query(Long.class)
                .single();
    }

    private static String listed(UUID purchase) {
        return READER.sql(
                        "select concat_ws('|', number, supplier_name, status, author_name,"
                                + " net_total, version) from app.purchase_order_list where id = ?")
                .param(purchase)
                .query(String.class)
                .single();
    }

    private static List<String> lines(UUID purchase) {
        return READER.sql(
                        "select concat_ws('|', position, sku, product_name, quantity, net,"
                                + " product_active) from app.purchase_order_line_list"
                                + " where purchase_order_id = ? order by position")
                .param(purchase)
                .query(String.class)
                .list();
    }

    private static int year() {
        return ADMIN.sql("select extract(year from now() at time zone 'Europe/Warsaw')::int")
                .query(Integer.class)
                .single();
    }

    private static List<Change> history(UUID purchase) {
        return ADMIN.sql(
                        "select operation, changes::text from audit.change_log"
                                + " where table_name = 'purchase_orders' and row_id = ? order by id")
                .param(purchase)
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
