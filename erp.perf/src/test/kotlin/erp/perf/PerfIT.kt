package erp.perf

import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.time.Instant
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.MountableFile

/**
 * Fills a small database once. The rules here are those that no constraint of the tables checks.
 */
class PerfIT {

    @Test
    fun makesAsMuchAsAsked() {
        assertThat(
                numbers(
                    """
                    select (select count(*) from app.invoices), (select count(*) from app.products),
                           (select count(*) from app.suppliers), (select count(*) from app.customers),
                           (select count(*) from app.purchase_orders),
                           (select count(*) from app.accounts where kind = 'person')
                    """,
                ),
            )
            .containsExactly(600, 800, 30, 100, 200, 12)
    }

    /** A new table must be added to the program, and then this test stops failing. */
    @Test
    fun fillsEveryTable() {
        val tables = owner {
            it.texts(
                "select schemaname || '.' || tablename from pg_tables " +
                    "where schemaname in ('app', 'audit')",
            )
        }
        assertThat(tables).hasSizeGreaterThan(20)
        assertThat(tables.filter { numbers("select count(*) from $it").single() == 0L }).isEmpty()
    }

    @Test
    fun coversEveryStatus() {
        fun statuses(table: String) = owner {
            it.texts("select distinct status from $table order by 1")
        }
        assertThat(statuses("app.orders"))
            .containsExactly("cancelled", "delivered", "pending", "shipped")
        assertThat(statuses("app.purchase_orders")).contains("cancelled", "received", "submitted")
        assertThat(statuses("app.invoices")).containsExactly("cancelled", "draft", "paid", "sent")
    }

    @Test
    fun listsTheProductsLowOnStock() {
        none(
            """
            select from app.products product
            left join app.stock_items item on item.product_id = product.id
            left join app.low_stock_products listed on listed.product_id = product.id
            where (product.low_stock_threshold > 0
                   and coalesce(item.quantity, 0) <= product.low_stock_threshold)
                  <> (listed.product_id is not null)
            """,
        )
    }

    @Test
    fun keepsTheStockEqualToItsMovements() {
        none(
            """
            select from app.stock_items item
            full join (select product_id, sum(change) as total from app.stock_movements group by 1) moved
                using (product_id)
            where item.quantity is distinct from moved.total
            """,
        )
        none(
            """
            select from (
                select quantity_after, sum(change) over (partition by product_id order by position) as total
                from app.stock_movements) movement
            where quantity_after <> total
            """,
        )
        none(
            """
            select from (
                select created_at, lag(created_at) over (order by position) as before
                from app.stock_movements) movement
            where created_at < before
            """,
        )
    }

    @Test
    fun movesTheGoodsOfEachDocument() {
        none(
            """
            select from app.orders join app.order_lines line on order_id = orders.id
            left join app.stock_movements issue
                on document_id = orders.id and issue.product_id = line.product_id and type = 'issue'
            where issue.change is distinct from -line.quantity
            """,
        )
        none(
            """
            select from app.purchase_orders join app.purchase_order_lines line on purchase_order_id = purchase_orders.id
            left join app.stock_movements receipt
                on document_id = purchase_orders.id and receipt.product_id = line.product_id
            where (status = 'received') <> (receipt.change is not distinct from line.quantity)
            """,
        )
        none(
            """
            select from app.orders where (status = 'cancelled')
                <> exists (select from app.stock_movements where document_id = orders.id and type = 'return')
            """,
        )
    }

    @Test
    fun addsUpEachDocument() {
        none(
            """
            select from app.orders where net_total <>
                (select sum(net) from app.order_lines where order_id = id)
            """,
        )
        none(
            """
            select from app.order_lines
            where net <> round(quantity * unit_price * (100 - discount) / 100, 2)
            """,
        )
        none(
            """
            select from app.purchase_orders where net_total <>
                (select sum(net) from app.purchase_order_lines where purchase_order_id = id)
            """,
        )
        none(
            """
            select from app.invoices
            join (select invoice_id, sum(net) as net, sum(vat) as vat from app.invoice_lines group by 1) line
                on invoice_id = id
            where (net_total, vat_total) is distinct from (net, vat)
            """,
        )
        none(
            """
            select from app.invoices join app.invoice_lines on invoice_id = id
            where vat <> round(net * vat_rate / 100, 2)
               or vat_pln is distinct from round(vat * exchange_rate, 2)
            """,
        )
    }

    @Test
    fun takesTheRateAndTheCheckOfTheDay() {
        none(
            """
            select from app.invoices left join app.exchange_rates on document_day = issue_date
            where exchange_rate is not null and exchange_rate is distinct from rate
            """,
        )
        none(
            """
            select from app.invoices
            left join app.vat_number_checks
                on country = buyer_tax_country and vat_number_checks.number = buyer_tax_number and checked_on = issue_date
            where id in (select invoice_id from app.invoice_lines where tax_basis = 'intra_eu_supply')
              and valid is not true
            """,
        )
    }

    /** In 1..n there is a place for every number, so n different ones leave no gap. */
    @Test
    fun numbersDocumentsWithoutGapsAndLetsTheApiGoOn() {
        for ((table, kind) in
            listOf("orders" to "SO", "purchase_orders" to "PO", "invoices" to "INV")) {
            none(
                """
                select from (
                    select split_part(number, '-', 2)::int as year, count(*) as documents,
                           max(split_part(number, '-', 3)::int) as last
                    from app.$table where number is not null group by 1) used
                full join (select * from app.document_numbers where kind = '$kind') counter using (year)
                where documents is distinct from last or last is distinct from last_number
                """,
            )
        }
        none(
            """
            select from (
                select issue_date, lag(issue_date) over (order by split_part(number, '-', 2)::int,
                       split_part(number, '-', 3)::int) as before
                from app.invoices where number is not null) invoice
            where issue_date < before
            """,
        )
    }

    /** What the triggers would have written: the last values in the log are those in the table. */
    @Test
    fun writesTheHistoryLikeTheTriggers() {
        for (table in
            listOf(
                "accounts",
                "categories",
                "products",
                "customers",
                "suppliers",
                "orders",
                "purchase_orders",
                "invoices",
                "export_evidence",
            )) {
            none(
                """
                select from (
                    select distinct on (row_id, key) row_id, key, value -> 'new' as last
                    from audit.change_log, jsonb_each(changes)
                    where table_name = '$table' order by row_id, key, id desc) log
                join app.$table saved on saved.id = row_id
                where (key not like '%\_at' and to_jsonb(saved) -> key is distinct from last)
                   or (key like '%\_at' and (to_jsonb(saved) ->> key)::timestamptz
                                                is distinct from (last #>> '{}')::timestamptz)
                """,
            )
            // Whatever is in the table and not empty must be in the log, for the columns it
            // follows.
            none(
                """
                with followed as (
                    select distinct key from audit.change_log, jsonb_object_keys(changes) key
                    where table_name = '$table')
                select from app.$table saved, jsonb_each(to_jsonb(saved)) field
                where field.key in (select key from followed) and field.value <> 'null'
                  -- The account from the migrations is older than its trigger.
                  and saved.id <> '00000000-0000-7000-8000-000000000001'
                  and not exists (select from audit.change_log
                                  where table_name = '$table' and row_id = saved.id and changes ? field.key)
                """,
            )
        }
        none(
            """
            select from app.orders where version <>
                (select count(*) from audit.change_log where table_name = 'orders' and row_id = orders.id)
            """,
        )
    }

    @Test
    fun keepsTheAdministratorOfTheApi() {
        val hashes = owner {
            it.texts("select password_hash from app.accounts where email = 'boss@example.com'")
        }
        val others = owner {
            it.texts("select distinct password_hash from app.accounts where email like 'user%'")
        }
        val encoder = BCryptPasswordEncoder()
        assertThat(encoder.matches("boss password", hashes.single())).isTrue()
        assertThat(encoder.matches("common password", others.single())).isTrue()
    }

    /** The triggers are off only during the load. */
    @Test
    fun leavesTheTriggersOn() {
        none("select from pg_trigger where not tgisinternal and tgenabled = 'D'")
    }

    @Test
    fun separatesTheDutiesOfLargePurchases() {
        none("select from app.purchase_orders where approved_by = author_id")
        none(
            """
            select from app.purchase_orders purchase
            where not exists (select from app.account_roles
                              where account_id = purchase.approved_by and role = 'purchasing')
              and approved_by is not null
            """,
        )
    }

    @Test
    fun refusesADatabaseInUse() {
        val before = numbers("select count(*) from audit.change_log")
        assertThatThrownBy { fill(settings(), SMALL) {} }
            .isInstanceOf(PerfException::class.java)
            .hasMessageContaining("is not empty, nothing was changed")
            .hasMessageContaining("app.accounts")
        assertThat(numbers("select count(*) from audit.change_log")).isEqualTo(before)
    }

    @Test
    fun neverTakesTheDatabaseFromTheSharedFile() {
        val values =
            mapOf("DB_OWNER_PASSWORD" to "x", "ERP_SEED_PASSWORD" to "y", "DB_NAME" to "erp")
        assertThat(Settings.from(values).databaseUrl).endsWith("/erp_perf")
    }

    private fun none(query: String) =
        assertThat(numbers("select count(*) from ($query) wrong").single()).`as`(query).isZero()

    private fun numbers(query: String): List<Long> = owner { connection ->
        connection.createStatement().use { statement ->
            val row = statement.executeQuery(query)
            row.next()
            (1..row.metaData.columnCount).map(row::getLong)
        }
    }

    companion object {
        private const val SECRET = "test-database"
        /** With so few documents every status appears only on some days, so the day is fixed. */
        private val NOW = Instant.parse("2026-12-22T13:00:00Z")
        private val SMALL =
            Sizes(
                invoices = 600,
                products = 800,
                suppliers = 30,
                users = 12,
                customers = 100,
                purchases = 200,
                days = 400,
            )
        private val POSTGRES =
            PostgreSQLContainer("postgres:18.7")
                .withUsername("postgres")
                .withPassword(SECRET)
                .withCopyFileToContainer(
                    MountableFile.forHostPath("../infrastructure/postgres/roles.sh"),
                    "/roles.sh",
                )

        @BeforeAll
        @JvmStatic
        fun fillOnce() {
            POSTGRES.start()
            val passwords =
                listOf("DB_OWNER_PASSWORD", "DB_APP_PASSWORD", "DB_READER_PASSWORD").joinToString(
                    " ",
                ) {
                    "$it=$SECRET"
                }
            val roles =
                POSTGRES.execInContainer(
                    "sh",
                    "-c",
                    "PGHOST=127.0.0.1 PGUSER=postgres PGPASSWORD=$SECRET DB_NAME=erp_perf $passwords " +
                        "bash /roles.sh",
                )
            check(roles.exitCode == 0) { roles.stderr }
            fill(settings(), SMALL, NOW, ::println)
        }

        private fun settings() =
            Settings.from(
                mapOf(
                    "DB_HOST" to POSTGRES.host,
                    "DB_PORT" to POSTGRES.firstMappedPort.toString(),
                    "DB_OWNER_PASSWORD" to SECRET,
                    "ERP_SEED_PASSWORD" to "common password",
                    "ERP_ADMIN_EMAIL" to "boss@example.com",
                    "ERP_ADMIN_PASSWORD" to "boss password",
                    "PERF_MIGRATIONS" to
                        Path.of("../erp.api/src/main/resources/db/migration").toString(),
                ),
            )

        private fun <T> owner(work: (Connection) -> T): T =
            DriverManager.getConnection(settings().databaseUrl, "erp_owner", SECRET).use(work)
    }
}
