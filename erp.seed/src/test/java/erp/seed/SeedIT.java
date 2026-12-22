package erp.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * Runs the whole program on a database with the real users and the migrations of the API, so a
 * changed procedure fails here at once.
 */
class SeedIT {

    private static final String SECRET = "test-database";
    private static final String PASSWORD = "common password";
    private static final String MIGRATIONS =
            "filesystem:../erp.api/src/main/resources/db/migration";

    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer("postgres:18.7")
                    .withUsername("postgres")
                    .withPassword(SECRET)
                    .withCopyFileToContainer(
                            MountableFile.forHostPath("../infrastructure/postgres/roles.sh"),
                            "/roles.sh");

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    @BeforeAll
    static void start() {
        POSTGRES.start();
    }

    /** Each test starts with a new database, as empty as after the first start of the API. */
    @BeforeEach
    void database() throws Exception {
        try (var admin = connect("postgres");
                var statement = admin.createStatement()) {
            statement.execute("drop database if exists erp with (force)");
        }
        createDatabase();
        migrate();
        saveRate();
    }

    /** The API does it soon after its start. */
    private static void saveRate() throws SQLException {
        execute(
                """
                call app.exchange_rate_save('EUR', (now() at time zone 'Europe/Warsaw')::date, 4.3000,
                    '246/A/NBP/2026', (now() at time zone 'Europe/Warsaw')::date - 1)
                """);
    }

    @Test
    void addsPeopleReadyToWork() throws Exception {
        assertThat(run(settings())).isZero();

        assertThat(text(out)).contains("Accounts: 9 added, 0 already there", "+ ewa.nowak@");
        assertThat(
                        query(
                                """
                                select name, array_to_string(roles, '+'), status, must_change_password
                                from app.account_list order by id
                                """))
                .containsExactly(
                        "Anna Zięba|administrator|active|f",
                        "Piotr Wrona|sales|active|f",
                        "Olga Sowa|warehouse|active|f",
                        "Jan Bielecki|purchasing|active|f",
                        "Ewa Nowak|finance|active|f",
                        "Zofia Lis|hr|active|t",
                        "Marek Dudek|finance+sales|active|f",
                        "Tomasz Gil|warehouse|blocked|t",
                        "Adam Król|purchasing|active|f");
        var encoder = new BCryptPasswordEncoder();
        var hashes = query("select password_hash from app.accounts where kind = 'person'");
        assertThat(hashes)
                .doesNotHaveDuplicates()
                .allMatch(hash -> encoder.matches(PASSWORD, hash));
    }

    @Test
    void theSystemCreatesTheDataAndPeopleMakePurchases() throws Exception {
        run(settings());

        assertThat(
                        query(
                                """
                                select distinct author.name, change.row_id in (select id from app.purchase_orders)
                                from audit.change_log change
                                join app.accounts author on author.id = change.actor_id
                                where change.operation = 'insert' and change.row_id <> author.id
                                order by 1
                                """))
                .containsExactly("Adam Król|t", "Jan Bielecki|t", "System|f");
        assertThat(query("select from audit.change_log where operation = 'insert'"))
                .hasSize(9 + 10 + 6 + 24 + 12 + 11 + 20 + 5 + 7);
        assertThat(
                        query(
                                """
                                select distinct created_by_name, type, coalesce(reason, document_type)
                                from app.stock_movement_list order by type
                                """))
                .containsExactly(
                        "System|adjustment|Opening stock",
                        "System|issue|order",
                        "Olga Sowa|receipt|purchase_order",
                        "System|return|order");
    }

    @Test
    void theSecondRunChangesNothingEvenAfterManualChanges() throws Exception {
        run(settings());
        execute(
                """
                update app.accounts set name = 'Ewa Kowalska', email = 'ewa@example.com'
                where email = 'ewa.nowak@example.com';
                update app.accounts set status = 'blocked' where email = 'olga.sowa@example.com';
                update app.categories set name = 'Oświetlenie' where name = 'Lampy';
                update app.categories set active = true where name = 'Dywany';
                update app.products set sku = 'LAMPA', price = 139.99 where sku = 'LMP-001';
                update app.products set name = 'Fotel', active = false where sku = 'KRZ-002';
                call app.stock_adjust(gen_random_uuid(), '00000000-0000-7000-8000-000000000302', -14, 'Sold');
                call app.stock_adjust(gen_random_uuid(), '00000000-0000-7000-8000-000000000301', 7, 'Found');
                update app.customers set name = 'Biuro Minus', tax_number = '1234563218', city = 'Gdynia'
                where name = 'Biuro Plus';
                update app.customers set name = 'Lucas', active = false where name = 'Łukasz Żak';
                call app.invoice_pay('00000000-0000-7000-8000-000000000701', 2);
                call app.invoice_cancel('00000000-0000-7000-8000-000000000706', 1);
                update app.suppliers set name = 'Ciemność', tax_number = '1234563218', active = false
                where name = 'Światło';
                call app.purchase_order_cancel('00000000-0000-7000-8000-000000000904', 3);
                call app.purchase_order_submit('00000000-0000-7000-8000-000000000906',
                    null, null, null, 1)
                """);
        var before = everything();
        var changes = query("select id from audit.change_log");
        out.reset();

        assertThat(run(settings())).isZero();

        assertThat(text(out))
                .contains(
                        "Accounts: 0 added, 9 already there",
                        "Catalog: 0 added, 30 already there",
                        "Stock: 0 added, 20 already there",
                        "Customers: 0 added, 12 already there",
                        "Orders: 0 added, 11 already there",
                        "Invoices: 0 added, 20 already there",
                        "Suppliers: 0 added, 5 already there",
                        "Purchases: 0 added, 7 already there")
                .doesNotContain("skipped");
        assertThat(everything()).isEqualTo(before);
        assertThat(query("select id from audit.change_log")).isEqualTo(changes);
    }

    @Test
    void addsGoodsForTwoPagesOfTheList() throws Exception {
        assertThat(run(settings())).isZero();

        assertThat(text(out))
                .contains("Catalog: 30 added, 0 already there", "+ LMP-001 Lampa biurkowa");
        assertThat(
                        query(
                                """
                                select category_name, category_active, count(*)
                                from app.product_list group by 1, 2 order by min(id::text)
                                """))
                .containsExactly(
                        "Lampy|t|4",
                        "Krzesła|t|4",
                        "Artykuły biurowe|t|4",
                        "Książki|t|4",
                        "Bezpieczeństwo|t|4",
                        "Dywany|f|4");
        assertThat(query("select distinct vat_category from app.products order by 1"))
                .containsExactly("reduced", "standard", "super_reduced", "zero");
        assertThat(query("select sku from app.products where not active"))
                .containsExactly("LMP-004");
        assertThat(
                        query(
                                """
                                select name, category_name, price, price_currency, cost, cost_currency,
                                       vat_category, low_stock_threshold, active
                                from app.product_list where sku = 'LMP-001'
                                """))
                .containsExactly("Lampa biurkowa|Lampy|129.99|PLN|80.00|PLN|standard|20|t");
    }

    @Test
    void someGoodsAreInStockSomeAreLowAndSomeAreMissing() throws Exception {
        assertThat(run(settings())).isZero();

        assertThat(text(out)).contains("Stock: 20 added, 0 already there", "+ BIU-001 1250");
        assertThat(query("select sku from app.product_list where stock = 0 order by sku"))
                .containsExactly("DYW-004", "KRZ-004", "KSI-003", "LMP-001");
        assertThat(
                        query(
                                """
                                select sku, stock, low_stock_threshold from app.product_list
                                where low_stock and stock > 0 order by sku
                                """))
                .containsExactly("BEZ-002|12|12", "BIU-003|45|80", "KRZ-002|2|3", "KSI-002|4|10");
    }

    @Test
    void leavesTheStockThatSomebodyHasCounted() throws Exception {
        execute(
                """
                call app.category_create('00000000-0000-7000-8000-000000000201', 'Lampy');
                call app.product_create('00000000-0000-7000-8000-000000000302', 'LMP-002', 'Lampa', '',
                    '00000000-0000-7000-8000-000000000201', 1, 'PLN', 1, 'PLN', 'zero', 0);
                call app.stock_adjust(gen_random_uuid(), '00000000-0000-7000-8000-000000000302', 5, 'Count');
                call app.stock_adjust(gen_random_uuid(), '00000000-0000-7000-8000-000000000302', -5, 'Sold');
                call app.product_create(gen_random_uuid(), 'LMP-003', 'Mine', '',
                    '00000000-0000-7000-8000-000000000201', 1, 'PLN', 1, 'PLN', 'zero', 0)
                """);

        assertThat(run(settings())).isZero();

        assertThat(text(out)).contains("Stock: 18 added, 1 already there");
        assertThat(
                        query(
                                """
                                select sku, stock from app.product_list
                                where sku in ('LMP-002', 'LMP-003') order by sku
                                """))
                .containsExactly("LMP-002|0", "LMP-003|0");
    }

    @Test
    void addsCompaniesAndPersonsAlsoFromAbroad() throws Exception {
        assertThat(run(settings())).isZero();

        assertThat(text(out)).contains("Customers: 12 added, 0 already there", "+ Biuro Plus");
        assertThat(
                        query(
                                """
                                select kind, country, count(*) from app.customer_list
                                group by 1, 2 order by 1, 2
                                """))
                .containsExactly(
                        "company|BE|1",
                        "company|DE|1",
                        "company|PL|6",
                        "person|BE|1",
                        "person|PL|3");
        assertThat(query("select name from app.customers where not active"))
                .containsExactly("Kancelaria Ćwik i Wspólnicy");
        assertThat(
                        query(
                                """
                                select kind, tax_id, email, phone, street, postal_code, city, country, active
                                from app.customer_list where name = 'Biuro Plus'
                                """))
                .containsExactly(
                        "company|PL0001000114|zamowienia@biuroplus.example.com|+48 12 000 00 01|Długa 14|31-147|Kraków|PL|t");
    }

    @Test
    void addsOrdersInEveryStatusAndMovesTheirGoods() throws Exception {
        assertThat(run(settings())).isZero();

        assertThat(text(out))
                .contains("Orders: 11 added, 0 already there")
                .doesNotContain("skipped");
        assertThat(
                        query(
                                """
                                select right(number, 5), customer_name, status, pickup, city, net_total,
                                       currency
                                from app.order_list order by number
                                """))
                .containsExactly(
                        "00001|Biuro Plus|delivered|f|Kraków|3265.75|PLN",
                        "00002|Szkoła Językowa Lingua|delivered|f|Warszawa|885.44|PLN",
                        "00003|Hotel Pod Łabędziem|shipped|f|Sopot|2616.90|PLN",
                        "00004|Bürobedarf Nord GmbH|shipped|t|Kraków|2876.80|PLN",
                        "00005|Łukasz Żak|cancelled|f|Kraków|349.00|PLN",
                        "00006|Pracownia Architektoniczna Żuraw|pending|f|Gdynia|1731.10|PLN",
                        "00007|Magazyn Północ|pending|f|Poznań|2175.61|PLN",
                        "00008|Biuro Plus|pending|f|Kraków|1267.00|PLN",
                        "00009|Bürobedarf Nord GmbH|shipped|t|Kraków|209.10|EUR",
                        "00010|Bürobedarf Nord GmbH|shipped|f|Berlin|899.00|PLN",
                        "00011|Bureau Central SA|pending|f|Bruxelles|899.00|PLN");
        assertThat(
                        query(
                                """
                                select id from app.orders
                                where net_total <> (select sum(net) from app.order_lines where order_id = id)
                                """))
                .isEmpty();
        // Every movement adds up to the stock, and goods of the cancelled order are back.
        assertThat(
                        query(
                                """
                                select product_id from app.stock_items
                                where quantity <> (select sum(change) from app.stock_movements movement
                                                   where movement.product_id = stock_items.product_id)
                                """))
                .isEmpty();
        assertThat(query("select stock from app.product_list where sku = 'LMP-002'"))
                .containsExactly("34");
        assertThat(
                        query(
                                "select from app.stock_movement_list"
                                        + " where product_id = '00000000-0000-7000-8000-000000000301'"))
                .isEmpty();
    }

    @Test
    void skipsOrdersWithoutTheirCustomerOrGoods() throws Exception {
        execute(
                """
                call app.customer_create(gen_random_uuid(), 'company', 'Mine', 'PL', '0001000114', '', '',
                    'Długa 1', '30-001', 'Kraków', 'PL');
                call app.category_create('00000000-0000-7000-8000-000000000201', 'Lampy');
                call app.product_create('00000000-0000-7000-8000-000000000302', 'LMP-002', 'Lampa', '',
                    '00000000-0000-7000-8000-000000000201', 1, 'PLN', 1, 'PLN', 'zero', 0);
                call app.stock_adjust(gen_random_uuid(), '00000000-0000-7000-8000-000000000302', 3, 'Count')
                """);

        assertThat(run(settings())).isZero();

        assertThat(text(out))
                .contains(
                        "Orders: 8 added, 0 already there",
                        "- skipped: Order of Biuro Plus: no such active customer",
                        "- skipped: Order of Pracownia Architektoniczna Żuraw: not enough LMP-002",
                        "Invoices: 18 added, 0 already there",
                        "- skipped: Invoice for Biuro Plus: no such order to invoice",
                        "- skipped: Invoice for Biuro Plus: no such active customer");
        // Nothing was issued, and then 20 pieces came with a purchase.
        assertThat(query("select stock from app.product_list where sku = 'LMP-002'"))
                .containsExactly("23");
        // No gap after the skipped ones.
        assertThat(query("select last_number from app.document_numbers where kind = 'SO'"))
                .containsExactly("8");
    }

    @Test
    void addsInvoicesInEveryStatusAndLeavesOrdersToInvoice() throws Exception {
        assertThat(run(settings())).isZero();

        assertThat(text(out))
                .contains("Invoices: 20 added, 0 already there", "+ INV-", "+ Draft Biuro Plus")
                .doesNotContain("skipped");
        assertThat(
                        query(
                                """
                                select right(id::text, 3), buyer_name, coalesce(right(order_number, 5), '-'),
                                       status, overdue, net_total, vat_total, gross_total
                                from app.invoice_list order by id
                                """))
                .containsExactly(
                        "701|Hotel Pod Łabędziem|-|sent|t|1170.00|269.10|1439.10",
                        "702|Biuro Plus|00001|paid|f|3265.75|751.13|4016.88",
                        "703|Szkoła Językowa Lingua|00002|sent|f|885.44|152.55|1037.99",
                        "704|Bürobedarf Nord GmbH|00004|cancelled|f|2876.80|661.66|3538.46",
                        "705|Bürobedarf Nord GmbH|00004|sent|f|2876.80|661.66|3538.46",
                        "706|Hotel Pod Łabędziem|00003|draft|f|2616.90|545.19|3162.09",
                        "707|Biuro Plus|-|draft|f|550.00|99.50|649.50",
                        "708|Bürobedarf Nord GmbH|00009|sent|f|209.10|48.09|257.19",
                        "709|Bürobedarf Nord GmbH|00010|sent|f|899.00|0.00|899.00",
                        "710|Bureau Central SA|00011|draft|f|899.00|206.77|1105.77",
                        "711|Pracownia Architektoniczna Żuraw|-|paid|f|1800.00|414.00|2214.00",
                        "712|Magazyn Północ|-|paid|f|1360.00|312.80|1672.80",
                        "713|Szkoła Językowa Lingua|-|paid|f|780.00|179.40|959.40",
                        "714|Hotel Pod Łabędziem|-|paid|f|1680.00|386.40|2066.40",
                        "715|Pracownia Architektoniczna Żuraw|-|paid|f|1700.00|391.00|2091.00",
                        "716|Magazyn Północ|-|sent|t|950.00|218.50|1168.50",
                        "717|Łukasz Żak|-|paid|f|255.00|58.65|313.65",
                        "718|Szkoła Językowa Lingua|-|paid|f|2400.00|552.00|2952.00",
                        "719|Hotel Pod Łabędziem|-|paid|f|1260.00|289.80|1549.80",
                        "720|Pracownia Architektoniczna Żuraw|-|sent|t|600.00|138.00|738.00");
        // Numbers grow together with dates, and each year starts again from one.
        assertThat(
                        query(
                                """
                                select id from (
                                    select id, number, 'INV-' || extract(year from issue_date) || '-'
                                        || lpad(row_number() over (
                                            partition by extract(year from issue_date) order by issue_date, id)::text, 5, '0')
                                        as expected
                                    from app.invoices where number is not null) numbered
                                where number <> expected
                                """))
                .isEmpty();
        assertThat(
                        query(
                                """
                                select id from app.invoices
                                where (net_total, vat_total) <>
                                    (select sum(net), sum(vat) from app.invoice_lines where invoice_id = id)
                                """))
                .isEmpty();
        assertThat(
                        query(
                                """
                                select right(number, 5) from app.order_list
                                where invoice_id is null and status <> 'cancelled' order by number
                                """))
                .containsExactly("00006", "00007", "00008");
    }

    @Test
    void sellsInEachOfTheLastSixMonths() throws Exception {
        assertThat(run(settings())).isZero();

        assertThat(
                        query(
                                """
                                select to_char(month, 'YYYY-MM') from generate_series(
                                    date_trunc('month', now() at time zone 'Europe/Warsaw') - interval '5 months',
                                    date_trunc('month', now() at time zone 'Europe/Warsaw'), interval '1 month') month
                                where not exists (
                                    select from app.sales_line_list
                                    where date_trunc('month', issue_date::timestamp) = month and net > 0)
                                """))
                .isEmpty();
    }

    @Test
    void addsSuppliersAlsoFromAbroadAndAnInactiveOne() throws Exception {
        assertThat(run(settings())).isZero();

        assertThat(text(out)).contains("Suppliers: 5 added, 0 already there", "+ Meble Podhale");
        assertThat(query("select name, tax_id, city, active from app.supplier_list order by id"))
                .containsExactly(
                        "Światło|PL0001000717|Katowice|t",
                        "Meble Podhale|PL0001000723|Nowy Targ|t",
                        "Papier Hurt|PL0001000746|Łódź|t",
                        "Nordlicht Leuchten GmbH|DE000000804|Hamburg|t",
                        "Dywany Wschód|PL0001000752|Białystok|f");
    }

    @Test
    void addsPurchasesInEveryStatusAndReceivesTheirGoods() throws Exception {
        assertThat(run(settings())).isZero();

        assertThat(text(out))
                .contains("Purchases: 7 added, 0 already there", "+ PO-")
                .doesNotContain("skipped");
        assertThat(
                        query(
                                """
                                select right(number, 5), supplier_name, status, author_name,
                                       coalesce(approved_by_name, '-'), coalesce(received_by_name, '-'), net_total
                                from app.purchase_order_list order by number
                                """))
                .containsExactly(
                        "00001|Światło|received|Adam Król|Adam Król|Olga Sowa|8151.00",
                        "00002|Meble Podhale|received|Jan Bielecki|Adam Król|Olga Sowa|11400.00",
                        "00003|Meble Podhale|cancelled|Adam Król|-|-|4050.00",
                        "00004|Światło|approved|Adam Król|Adam Król|-|8000.00",
                        "00005|Meble Podhale|submitted|Jan Bielecki|-|-|15200.00",
                        "00006|Papier Hurt|draft|Adam Król|-|-|2219.50",
                        "00007|Nordlicht Leuchten GmbH|submitted|Jan Bielecki|-|-|3000.00");
        assertThat(
                        query(
                                """
                                select id from app.purchase_orders
                                where net_total <> (select sum(net) from app.purchase_order_lines
                                                    where purchase_order_id = id)
                                """))
                .isEmpty();
        assertThat(
                        query(
                                """
                                select product.sku, movement.change, movement.quantity_after, right(movement.document_number, 5)
                                from app.stock_movements movement
                                join app.products product on product.id = movement.product_id
                                where movement.type = 'receipt' order by 1
                                """))
                .containsExactly(
                        "KRZ-001|30|48|00002", "LMP-002|20|34|00001", "LMP-003|30|50|00001");
    }

    @Test
    void documentsInEuroKeepTheRateForToday() throws Exception {
        assertThat(run(settings())).isZero();

        assertThat(
                        query(
                                """
                                select right(id::text, 3), currency, net_total, exchange_rate,
                                       exchange_rate_table, exchange_rate_date = current_rate.published_on
                                from (select id, currency, net_total, exchange_rate, exchange_rate_table,
                                             exchange_rate_date from app.orders
                                      union all select id, currency, net_total, exchange_rate,
                                             exchange_rate_table, exchange_rate_date from app.invoices
                                      union all select id, currency, net_total, exchange_rate,
                                             exchange_rate_table, exchange_rate_date
                                             from app.purchase_orders) document
                                cross join (select published_on from app.exchange_rates) current_rate
                                where currency = 'EUR' or exchange_rate is not null order by 1
                                """))
                .containsExactly(
                        "609|EUR|209.10|4.3000|246/A/NBP/2026|t",
                        "708|EUR|209.10|4.3000|246/A/NBP/2026|t",
                        "907|EUR|3000.00|4.3000|246/A/NBP/2026|t");
        assertThat(
                        query(
                                """
                                select unit_price, net, vat, vat_pln, gross from app.invoice_lines
                                where vat_pln is not null
                                """))
                .containsExactly("20.91|209.10|48.09|206.79|257.19");
    }

    @Test
    void documentsInEuroWaitForTheRate() throws Exception {
        execute("delete from app.exchange_rates");

        assertThat(run(settings())).isZero();

        assertThat(text(out))
                .contains(
                        "Orders: 10 added, 0 already there",
                        "- skipped: Order of Bürobedarf Nord GmbH: no exchange rate for today yet",
                        "Invoices: 19 added, 0 already there",
                        "- skipped: Invoice for Bürobedarf Nord GmbH: no such order to invoice",
                        "Purchases: 6 added, 0 already there",
                        "- skipped: Purchase from Nordlicht Leuchten GmbH: no exchange rate for today yet");

        saveRate();
        out.reset();
        assertThat(run(settings())).isZero();

        assertThat(text(out))
                .contains(
                        "Orders: 1 added, 10 already there",
                        "Invoices: 1 added, 19 already there",
                        "Purchases: 1 added, 6 already there")
                .doesNotContain("skipped");
    }

    /** The order was saved on another day, so only the VAT in PLN is at the rate for today. */
    @Test
    void anInvoiceTakesTheAmountsOfItsOrder() throws Exception {
        execute("alter procedure app.invoice_create rename to invoice_create_later");
        assertThat(run(settings())).isEqualTo(1);
        execute(
                """
                alter procedure app.invoice_create_later rename to invoice_create;
                update app.exchange_rates set rate = 4.0000, table_number = '247/A/NBP/2026'
                """);

        assertThat(run(settings())).isZero();

        assertThat(
                        query(
                                """
                                select invoice.net_total, invoice.exchange_rate, line.vat, line.vat_pln
                                from app.invoices invoice
                                join app.invoice_lines line on line.invoice_id = invoice.id
                                where invoice.currency = 'EUR'
                                """))
                .containsExactly("209.10|4.0000|48.09|192.36");
    }

    @Test
    void skipsPurchasesWithoutTheirSupplierGoodsOrPeople() throws Exception {
        execute(
                """
                call app.supplier_create(gen_random_uuid(), 'Mine', 'PL', '0001000746', '', '',
                    'Długa 1', '30-001', 'Kraków', 'PL');
                call app.category_create('00000000-0000-7000-8000-000000000201', 'Lampy');
                call app.product_create(gen_random_uuid(), 'LMP-001', 'Mine', '',
                    '00000000-0000-7000-8000-000000000201', 1, 'PLN', 1, 'PLN', 'zero', 0);
                insert into app.accounts (id, email, name, password_hash, must_change_password)
                values (gen_random_uuid(), 'jan.bielecki@example.com', 'Mine', 'hash', false)
                """);

        assertThat(run(settings())).isZero();

        assertThat(text(out))
                .contains(
                        "Suppliers: 4 added, 1 already there",
                        "Purchases: 2 added, 0 already there",
                        "- skipped: Purchase from Meble Podhale: Jan Bielecki does not work in purchasing",
                        "- skipped: Purchase from Światło: no such active product LMP-001",
                        "- skipped: Purchase from Papier Hurt: no such active supplier");
        // No gap after the skipped ones.
        assertThat(query("select last_number from app.document_numbers where kind = 'PO'"))
                .containsExactly("2");
    }

    @Test
    void aFailureLeavesNoHalfOfAPurchase() throws Exception {
        // Fails after the first purchase has been approved.
        execute("drop procedure app.purchase_order_receive");

        assertThat(run(settings())).isEqualTo(1);

        assertThat(query("select from app.purchase_orders")).isEmpty();
        assertThat(query("select from app.document_numbers where kind = 'PO'")).isEmpty();
        assertThat(query("select from app.stock_movements where type = 'receipt'")).isEmpty();
    }

    @Test
    void theVatRatesAreTheCurrentOnes() throws Exception {
        for (var rate : InvoicesSeed.VAT_RATES.entrySet()) {
            assertThat(
                            query(
                                    """
                                    select rate::int from app.vat_rates
                                    where country = 'PL' and category = '%s' and valid_from <= current_date
                                    order by valid_from desc limit 1
                                    """
                                            .formatted(rate.getKey())))
                    .containsExactly(rate.getValue().toString());
        }
    }

    @Test
    void goodsForGermanyAreSoldWithoutVatAndStillNeedEvidence() throws Exception {
        assertThat(run(settings())).isZero();

        assertThat(query("select right(id::text, 3) from app.invoice_list where evidence_missing"))
                .containsExactly("709");
        assertThat(
                        query(
                                """
                                select right(invoice.id::text, 3), invoice.delivery_country, line.vat_rate,
                                       line.vat_country, line.tax_basis
                                from app.invoices invoice
                                join app.invoice_lines line on line.invoice_id = invoice.id
                                where invoice.delivery_country <> 'PL' order by 1
                                """))
                .containsExactly("709|DE|0.00|PL|intra_eu_supply", "710|BE|23.00|PL|domestic");
        // The API asks about the number of the draft itself.
        assertThat(
                        query(
                                """
                                select checked.country, checked.number, valid, source, issue_date = checked_on
                                from app.vat_number_checks checked
                                join app.invoices invoice on buyer_tax_number = checked.number
                                    and right(invoice.id::text, 3) = '709'
                                """))
                .containsExactly("DE|000000071|t|vies|t");
        assertThat(query("select from app.vat_number_checks")).hasSize(1);
    }

    @Test
    void withoutAValidNumberTheInvoiceIsSkipped() throws Exception {
        execute(
                """
                call app.vat_number_check_save('DE', '000000071',
                    (now() at time zone 'Europe/Warsaw')::date, false)
                """);

        assertThat(run(settings())).isZero();

        assertThat(text(out))
                .contains(
                        "Invoices: 19 added, 0 already there",
                        "- skipped: Invoice for Bürobedarf Nord GmbH: the VAT number is not valid today");

        execute(
                """
                update app.customers set tax_number = '000000072' where tax_number = '000000071'
                """);
        out.reset();
        assertThat(run(settings())).isZero();

        assertThat(text(out))
                .contains(
                        "- skipped: Invoice for Bürobedarf Nord GmbH: the VAT number has changed");
        assertThat(query("select from app.invoices")).hasSize(19);
    }

    @Test
    void skipsInvoicesOfOrdersThatSomebodyHasInvoiced() throws Exception {
        run(settings());
        // A draft may be deleted, and then its order may get another invoice.
        execute(
                """
                call app.invoice_delete('00000000-0000-7000-8000-000000000706', 1);
                call app.invoice_create('00000000-0000-4000-8000-000000000001',
                    '00000000-0000-7000-8000-000000000603', '00000000-0000-7000-8000-000000000503',
                    'PL', current_date, 'PLN', 0, 0, 0, '[]')
                """);
        out.reset();

        assertThat(run(settings())).isZero();

        assertThat(text(out))
                .contains(
                        "Invoices: 0 added, 19 already there",
                        "- skipped: Invoice for Hotel Pod Łabędziem: no such order to invoice");
        assertThat(query("select from app.invoices")).hasSize(20);
    }

    @Test
    void anInvoiceHasTheCurrentDataOfItsCustomer() throws Exception {
        // As in a database that was filled before there were any sample invoices.
        execute("alter procedure app.invoice_create rename to invoice_create_later");
        assertThat(run(settings())).isEqualTo(1);
        execute(
                """
                alter procedure app.invoice_create_later rename to invoice_create;
                update app.customers set name = 'Lingua Nova', city = 'Gdynia', active = false
                where name = 'Szkoła Językowa Lingua'
                """);

        assertThat(run(settings())).isZero();

        assertThat(
                        query(
                                """
                                select buyer_name, buyer_city, buyer_tax_number from app.invoices
                                where id = '00000000-0000-7000-8000-000000000703'
                                """))
                .containsExactly("Lingua Nova|Gdynia|0001000226");
    }

    @Test
    void aFailureLeavesNoHalfOfAnInvoice() throws Exception {
        // Fails after the invoice, the first one of its order, has got its number.
        execute("drop procedure app.invoice_cancel");

        assertThat(run(settings())).isEqualTo(1);

        assertThat(query("select right(id::text, 3) from app.invoices where order_id is not null"))
                .containsExactlyInAnyOrder("702", "703");
        assertThat(query("select sum(last_number) from app.document_numbers where kind = 'INV'"))
                .isEqualTo(query("select count(*) from app.invoices"));
        assertThat(query("select from app.order_list where invoice_id is not null")).hasSize(2);
    }

    @Test
    void aFailureLeavesNoHalfOfAnOrder() throws Exception {
        // Fails after the first order has been saved and its goods have left.
        execute("drop procedure app.order_deliver");

        assertThat(run(settings())).isEqualTo(1);

        assertThat(query("select from app.orders")).isEmpty();
        assertThat(query("select from app.document_numbers")).isEmpty();
        assertThat(query("select from app.stock_movements where type <> 'adjustment'")).isEmpty();
    }

    @Test
    void leavesACompanyThatSomebodyAddedWithTheSameTaxNumber() throws Exception {
        execute(
                """
                call app.customer_create(gen_random_uuid(), 'company', 'Mine', 'PL', '0001000114', '', '',
                    'Długa 1', '30-001', 'Kraków', 'PL')
                """);

        assertThat(run(settings())).isZero();

        assertThat(text(out)).contains("Customers: 11 added, 1 already there");
        assertThat(query("select name from app.customers where tax_number = '0001000114'"))
                .containsExactly("Mine");
    }

    @Test
    void usesACategoryThatSomebodyCreatedWithTheSameName() throws Exception {
        execute(
                """
                insert into app.categories (id, name, created_by)
                values ('00000000-0000-4000-8000-000000000001', 'LAMPY', app.current_actor());
                insert into app.products (id, sku, name, description, category_id, price, price_currency,
                    cost, cost_currency, vat_category, low_stock_threshold, created_by)
                values (gen_random_uuid(), 'lmp-001', 'Mine', '', '00000000-0000-4000-8000-000000000001',
                    1, 'PLN', 1, 'PLN', 'zero', 0, app.current_actor())
                """);

        assertThat(run(settings())).isZero();

        assertThat(text(out)).contains("Catalog: 28 added, 2 already there");
        assertThat(
                        query(
                                """
                                select name from app.product_list where category_name = 'LAMPY'
                                order by lower(sku)
                                """))
                .containsExactly("Mine", "Lampa stojąca", "Lampa sufitowa", "Świetlówka 18 W");
    }

    @Test
    void aFailureLeavesNoHalfOfACategory() throws Exception {
        // Fails at the last product of the first category.
        execute("drop procedure app.product_set_active");

        assertThat(run(settings())).isEqualTo(1);

        assertThat(text(err)).startsWith("The database refused: ");
        assertThat(query("select from app.categories")).isEmpty();
        assertThat(query("select from app.products")).isEmpty();
    }

    @Test
    void leavesAnAccountThatSomebodyCreatedWithTheSameEmail() throws Exception {
        execute(
                """
                insert into app.accounts (id, email, name, password_hash, must_change_password)
                values (gen_random_uuid(), 'EWA.Nowak@example.com', 'Mine', 'hash', false)
                """);

        assertThat(run(settings())).isZero();

        assertThat(text(out)).contains("Accounts: 8 added, 1 already there");
        assertThat(query("select name from app.accounts where lower(email) like 'ewa%'"))
                .containsExactly("Mine");
    }

    @Test
    void aFailureLeavesNoHalfOfAnAccount() throws Exception {
        // Fails in the second step of the first person.
        execute("drop procedure app.account_password_change");

        assertThat(run(settings())).isEqualTo(1);

        assertThat(text(err)).startsWith("The database refused: ");
        assertThat(query("select from app.accounts where kind = 'person'")).isEmpty();
    }

    @Test
    void saysThatTheApiHasToStartFirst() throws Exception {
        try (var admin = connect("postgres");
                var statement = admin.createStatement()) {
            statement.execute("drop database erp with (force)");
        }
        createDatabase();

        assertThat(run(settings())).isEqualTo(1);

        assertThat(text(err)).contains("Start the API once");
    }

    @Test
    void doesNotShowPasswords() throws Exception {
        run(settings());
        var wrong = new HashMap<>(settings());
        wrong.put("DB_APP_PASSWORD", "wrong-secret");
        assertThat(run(wrong)).isEqualTo(1);

        assertThat(text(err)).startsWith("Cannot connect to jdbc:postgresql://");
        assertThat(text(out) + text(err)).doesNotContain(PASSWORD, SECRET, "wrong-secret", "$2a$");
    }

    private int run(Map<String, String> values) {
        return SeedApplication.run(
                () -> Settings.from(values),
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
    }

    private static String text(ByteArrayOutputStream stream) {
        return stream.toString(StandardCharsets.UTF_8);
    }

    private static Map<String, String> settings() {
        return Map.of(
                "DB_HOST", POSTGRES.getHost(),
                "DB_PORT", POSTGRES.getMappedPort(5432).toString(),
                "DB_APP_PASSWORD", SECRET,
                "DB_READER_PASSWORD", SECRET,
                "ERP_SEED_PASSWORD", PASSWORD);
    }

    private static void createDatabase() throws IOException, InterruptedException {
        var result =
                POSTGRES.execInContainer(
                        "env",
                        "PGHOST=127.0.0.1",
                        "PGUSER=postgres",
                        "PGPASSWORD=" + SECRET,
                        "DB_NAME=erp",
                        "DB_OWNER_PASSWORD=" + SECRET,
                        "DB_APP_PASSWORD=" + SECRET,
                        "DB_READER_PASSWORD=" + SECRET,
                        "bash",
                        "/roles.sh");
        assertThat(result.getExitCode()).as(result.getStderr()).isZero();
    }

    private static void migrate() {
        Flyway.configure()
                .dataSource(url("erp"), "erp_owner", SECRET)
                .defaultSchema("migrations")
                .locations(MIGRATIONS)
                .load()
                .migrate();
    }

    private static String url(String database) {
        return "jdbc:postgresql://%s:%d/%s"
                .formatted(POSTGRES.getHost(), POSTGRES.getMappedPort(5432), database);
    }

    /** The superuser prepares data and checks results behind the back of the program. */
    private static Connection connect(String database) throws SQLException {
        return DriverManager.getConnection(url(database), "postgres", SECRET);
    }

    private static List<String> everything() throws SQLException {
        return query(
                """
                select accounts::text from app.accounts
                union all select categories::text from app.categories
                union all select products::text from app.products
                union all select stock_items::text from app.stock_items
                union all select stock_movements::text from app.stock_movements
                union all select customers::text from app.customers
                union all select orders::text from app.orders
                union all select order_lines::text from app.order_lines
                union all select invoices::text from app.invoices
                union all select invoice_lines::text from app.invoice_lines
                union all select vat_number_checks::text from app.vat_number_checks
                union all select suppliers::text from app.suppliers
                union all select purchase_orders::text from app.purchase_orders
                union all select purchase_order_lines::text from app.purchase_order_lines
                union all select document_numbers::text from app.document_numbers
                order by 1
                """);
    }

    private static void execute(String sql) throws SQLException {
        try (var admin = connect("erp");
                var statement = admin.createStatement()) {
            // Audit triggers need an author.
            statement.execute("set erp.actor_id = '%s'".formatted(Database.SYSTEM));
            statement.execute(sql);
        }
    }

    /** Each row as its values with a bar between them. */
    private static List<String> query(String sql) throws SQLException {
        try (var admin = connect("erp");
                var statement = admin.createStatement();
                var rows = statement.executeQuery(sql)) {
            var found = new ArrayList<String>();
            while (rows.next()) {
                var values = new ArrayList<String>();
                for (int i = 1; i <= rows.getMetaData().getColumnCount(); i++) {
                    values.add(rows.getString(i));
                }
                found.add(String.join("|", values));
            }
            return found;
        }
    }
}
