package erp.sales;

import static erp.catalog.CatalogRows.SYSTEM;
import static erp.catalog.CatalogRows.addCategory;
import static erp.catalog.CatalogRows.addProduct;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.testing.Concurrently;
import erp.testing.DatabaseSupport;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** What orders expect from the database itself, without the application in between. */
class OrderTablesIT extends DatabaseSupport {

    /** The same user as in the application. */
    private static final JdbcClient APP =
            JdbcClient.create(
                    new DriverManagerDataSource(
                            URL + "?options=-c%20erp.actor_id=" + SYSTEM, "erp_app", "test"));

    private static final JdbcClient READER =
            JdbcClient.create(new DriverManagerDataSource(URL, "erp_reader", "test"));

    record Line(int position, String sku, int quantity, BigDecimal discount, BigDecimal net) {}

    record Change(String operation, String changes) {}

    private UUID customer;
    private UUID lamp;
    private UUID chair;

    @BeforeEach
    void customerAndProducts() {
        customer = CustomerRows.addPerson("Jan Nowak");
        var category = addCategory("Biuro");
        lamp = addProduct("LMP-001", "Lampa", category);
        chair = addProduct("KRZ-001", "Krzesło", category);
    }

    @Test
    void anOrderIsSavedWithItsLinesInTheGivenOrder() {
        var id = UUID.randomUUID();

        var number =
                create(id, UUID.randomUUID(), lines(line(lamp, "LMP-001"), line(chair, "KRZ-001")));

        assertThat(number).isEqualTo("SO-%s-00001".formatted(yearInPoland()));
        assertThat(
                        READER.sql(
                                        "select position, sku, quantity, discount, net"
                                                + " from app.order_line_list where order_id = ?"
                                                + " order by position")
                                .param(id)
                                .query(Line.class)
                                .list())
                .containsExactly(
                        new Line(1, "LMP-001", 30, amount("10.00"), amount("3509.73")),
                        new Line(2, "KRZ-001", 30, amount("10.00"), amount("3509.73")));
        assertThat(
                        READER.sql(
                                        "select concat_ws('|', number, customer_name, status, pickup,"
                                                + " street, country, currency, net_total, version,"
                                                + " created_by_name) from app.order_list")
                                .query(String.class)
                                .single())
                .isEqualTo(number + "|Jan Nowak|pending|f|Długa 14|PL|PLN|7019.46|1|System");
    }

    @Test
    void numbersFollowOneAnotherAndTheYearIsTheOneInPoland() {
        assertThat(nextNumber("SO", "2026-12-31 22:59:59Z")).isEqualTo("SO-2026-00001");
        assertThat(nextNumber("SO", "2026-12-31 22:59:59Z")).isEqualTo("SO-2026-00002");
        // In UTC it is still the old year.
        assertThat(nextNumber("SO", "2026-12-31 23:00:00Z")).isEqualTo("SO-2027-00001");
        assertThat(nextNumber("INV", "2026-12-31 22:59:59Z")).isEqualTo("INV-2026-00001");
    }

    @Test
    void aNumberMayGrowOverFiveDigits() {
        ADMIN.sql("insert into app.document_numbers values ('SO', 2026, 99999)").update();

        assertThat(nextNumber("SO", "2026-06-01 12:00:00Z")).isEqualTo("SO-2026-100000");
    }

    @Test
    void theApplicationCannotTakeANumberItself() {
        assertThatThrownBy(() ->
                        APP.sql("select app.next_document_number('SO', now())")
                                .query(String.class)
                                .single())
                .hasMessageContaining("permission denied for function next_document_number");
    }

    @Test
    void aRefusedOrderDoesNotUseUpANumber() {
        var key = UUID.randomUUID();
        create(UUID.randomUUID(), key, lines(line(lamp, "LMP-001")));
        assertThatThrownBy(() -> create(UUID.randomUUID(), key, lines(line(lamp, "LMP-001"))))
                .isInstanceOf(DuplicateKeyException.class);

        assertThat(create(UUID.randomUUID(), UUID.randomUUID(), lines(line(lamp, "LMP-001"))))
                .endsWith("-00002");
    }

    @Test
    void aRequestKeyBelongsToOneOrderOfOnePerson() {
        var key = UUID.randomUUID();
        create(UUID.randomUUID(), key, lines(line(lamp, "LMP-001")));

        assertThatThrownBy(() -> create(UUID.randomUUID(), key, lines(line(chair, "KRZ-001"))))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("ux_order_request_key");
        // Somebody else may have the same key and gets an order of their own.
        var other = addPersonAccount();
        assertThat(
                        ADMIN.sql(
                                        """
                                        insert into app.orders (id, number, request_key, customer_id,
                                            pickup, street, postal_code, city, country, currency,
                                            net_total, created_by)
                                        select gen_random_uuid(), 'SO-other', request_key, customer_id,
                                            pickup, street, postal_code, city, country, currency,
                                            net_total, ?
                                        from app.orders
                                        """)
                                .param(other)
                                .update())
                .isEqualTo(1);
    }

    @Test
    void aProductIsInAnOrderOnce() {
        assertThatThrownBy(() ->
                        create(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                lines(line(lamp, "LMP-001"), line(lamp, "LMP-001"))))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("ux_order_line_product");
        assertThat(ADMIN.sql("select count(*) from app.orders").query(Integer.class).single())
                .isZero();
    }

    @Test
    void aMoveSavesItsTimeAndANewVersion() {
        var order = create();

        assertThat(move("ship", order, 1)).isEqualTo(2);
        assertThat(move("deliver", order, 2)).isEqualTo(3);

        assertThat(
                        READER.sql(
                                        "select status = 'delivered' and shipped_at is not null"
                                                + " and delivered_at is not null"
                                                + " and cancelled_at is null from app.order_list")
                                .query(Boolean.class)
                                .single())
                .isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ship", "cancel"})
    void aStaleVersionIsRefused(String procedure) {
        var order = create();
        move("ship", order, 1);

        assertThatThrownBy(() -> move(procedure, order, 1))
                .rootCause()
                .isInstanceOfSatisfying(
                        SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo("ER002"));
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "status = 'draft'",
                "status = 'shipped'",
                "status = 'delivered', delivered_at = now()",
                "status = 'cancelled'",
                "shipped_at = now()",
                "status = 'cancelled', cancelled_at = now(), shipped_at = now()",
            })
    void aStatusWithoutItsTimesIsStopped(String change) {
        create();

        assertThatThrownBy(() -> ADMIN.sql("update app.orders set " + change).update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_order_status");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "update app.orders set net_total = 1",
                "update app.orders set city = 'Gdańsk'",
                "update app.orders set customer_id = customer_id",
                "delete from app.orders",
                "update app.order_lines set quantity = 1",
                "delete from app.order_lines",
            })
    void theContentNeverChanges(String change) {
        create();

        assertThatThrownBy(() -> ADMIN.sql(change).update())
                .hasMessageContaining("The content of an order never changes");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "\"quantity\": 0",
                "\"discount\": 100.01",
                "\"discount\": -1",
                "\"unit_price\": -1",
                "\"net\": -1",
                "\"vat_category\": \"other\"",
            })
    void wrongLinesAreStopped(String field) {
        var line = line(lamp, "LMP-001");
        // The last of two equal keys counts.
        var wrong = line.substring(0, line.length() - 1) + ", " + field + "}";

        assertThatThrownBy(() -> create(UUID.randomUUID(), UUID.randomUUID(), lines(wrong)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void historyKeepsWhatChanged() {
        var order = create();
        move("cancel", order, 1);

        var changes =
                ADMIN.sql(
                                "select operation, changes::text from audit.change_log"
                                        + " where table_name = 'orders' and row_id = ? order by id")
                        .param(order)
                        .query(Change.class)
                        .list();
        assertThat(changes).extracting(Change::operation).containsExactly("insert", "update");
        assertThat(changes.get(1).changes())
                .contains("\"status\": {\"new\": \"cancelled\", \"old\": \"pending\"}")
                .contains("cancelled_at")
                .doesNotContain("version");
    }

    /** A new column without its place in the history fails here. */
    @Test
    void historyKnowsEveryColumnWithData() {
        var known =
                ADMIN.sql("select pg_get_functiondef('audit.log_order'::regproc)")
                        .query(String.class)
                        .single();
        var columns =
                ADMIN.sql(
                                """
                                select column_name from information_schema.columns
                                where table_schema = 'app' and table_name = 'orders'
                                  and column_name not in
                                      ('id', 'request_key', 'version', 'created_at', 'created_by')
                                """)
                        .query(String.class)
                        .list();

        assertThat(columns).isNotEmpty().allSatisfy(c -> assertThat(known).contains("new." + c));
    }

    @Test
    void concurrentOrdersGetDifferentNumbers() throws Exception {
        var numbers =
                Concurrently.run(
                        Collections.nCopies(
                                20,
                                () ->
                                        create(
                                                UUID.randomUUID(),
                                                UUID.randomUUID(),
                                                lines(line(lamp, "LMP-001")))));

        assertThat(numbers)
                .containsExactlyInAnyOrderElementsOf(
                        IntStream.rangeClosed(1, 20)
                                .mapToObj(i -> "SO-%s-%05d".formatted(yearInPoland(), i))
                                .toList());
    }

    private UUID create() {
        var id = UUID.randomUUID();
        create(id, UUID.randomUUID(), lines(line(lamp, "LMP-001")));
        return id;
    }

    private String create(UUID id, UUID key, List<String> lines) {
        return APP.sql(
                        """
                        call app.order_create(?, ?, ?, false, 'Długa 14', '31-147', 'Kraków', 'PL',
                            'PLN', null, null, null, ?, ?::jsonb, null)
                        """)
                .params(
                        id,
                        key,
                        customer,
                        amount("3509.73").multiply(BigDecimal.valueOf(lines.size())),
                        lines.toString())
                .query(String.class)
                .single();
    }

    private static List<String> lines(String... lines) {
        return List.of(lines);
    }

    private static String line(UUID product, String sku) {
        return """
        {"product_id": "%s", "sku": "%s", "product_name": "Lampa", "vat_category": "standard",\
         "quantity": 30, "unit_price": 129.99, "discount": 10, "net": 3509.73}\
        """
                .formatted(product, sku);
    }

    private static long move(String procedure, UUID order, long version) {
        return APP.sql("call app.order_" + procedure + "(?, ?)")
                .params(order, version)
                .query(Long.class)
                .single();
    }

    private static String nextNumber(String kind, String at) {
        return ADMIN.sql("select app.next_document_number(?, ?::timestamptz)")
                .params(kind, at)
                .query(String.class)
                .single();
    }

    private static UUID addPersonAccount() {
        return ADMIN.sql(
                        "insert into app.accounts (id, email, name, password_hash, must_change_password)"
                                + " values (gen_random_uuid(), 'anna@example.com', 'Anna', 'x', false)"
                                + " returning id")
                .query(UUID.class)
                .single();
    }

    private static int yearInPoland() {
        return ADMIN.sql("select extract(year from now() at time zone 'Europe/Warsaw')::int")
                .query(Integer.class)
                .single();
    }

    private static BigDecimal amount(String text) {
        return new BigDecimal(text);
    }
}
