package erp.perf

import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import org.flywaydb.core.Flyway

/** The owner of the tables, because only the owner may write to them without the procedures. */
class Database(private val settings: Settings) {

    /** The same migrations and the same place for their history as in the API. */
    fun migrate() {
        Flyway.configure()
            .dataSource(settings.databaseUrl, OWNER, settings.ownerPassword)
            .defaultSchema("migrations")
            .locations("filesystem:${settings.migrations}")
            .failOnMissingLocations(true)
            .load()
            .migrate()
    }

    /**
     * Everything is saved together or nothing is. The own triggers do not run: the guards and the
     * history work row by row. The database still checks all the constraints.
     */
    fun load(work: (Connection) -> Unit) = connect { connection ->
        connection.autoCommit = false
        try {
            refuseUsed(connection)
            val tables = tablesWithTriggers(connection)
            connection.execute(tables.map { "alter table $it disable trigger user" })
            work(connection)
            connection.execute(tables.map { "alter table $it enable trigger user" })
            connection.commit()
        } catch (e: Throwable) {
            connection.rollback()
            throw e
        }
    }

    /** Without it the planner would know nothing about the new rows. */
    fun analyze() = connect { it.execute(listOf("vacuum (analyze)")) }

    /** Real data must never mix with this, so there is no option to skip the check. */
    private fun refuseUsed(connection: Connection) {
        connection.execute(listOf("set local lock_timeout = '5s'"))
        val used =
            connection
                .texts(
                    """
                select format('%I.%I', schemaname, tablename) from pg_tables
                where schemaname in ('app', 'audit') order by 1
                """,
                )
                .filter { it !in FILLED_BY_MIGRATIONS }
                .filter { connection.texts("select 'used' from $it limit 1").isNotEmpty() }
        val people =
            connection.texts("select email from app.accounts where kind = 'person' limit 1")
        if (used.isNotEmpty() || people.isNotEmpty()) {
            val names = used + if (people.isEmpty()) listOf() else listOf("app.accounts")
            throw PerfException(
                "${settings.databaseUrl} is not empty, nothing was changed. " +
                    "Rows found in: ${names.joinToString()}",
            )
        }
    }

    private fun tablesWithTriggers(connection: Connection) =
        connection.texts(
            """
            select distinct format('%I.%I', space.nspname, class.relname)
            from pg_trigger trigger
            join pg_class class on class.oid = trigger.tgrelid
            join pg_namespace space on space.oid = class.relnamespace
            where not trigger.tgisinternal and space.nspname in ('app', 'audit') order by 1
            """,
        )

    private fun <T> connect(work: (Connection) -> T): T {
        val connection =
            try {
                DriverManager.getConnection(settings.databaseUrl, OWNER, settings.ownerPassword)
            } catch (e: SQLException) {
                throw PerfException("Cannot connect to ${settings.databaseUrl}: ${e.message}", e)
            }
        return connection.use(work)
    }

    private companion object {
        const val OWNER = "erp_owner"
        /** The accounts have a check of their own, and the system one is in the log. */
        val FILLED_BY_MIGRATIONS = setOf("app.accounts", "app.vat_rates", "audit.change_log")
    }
}

internal fun Connection.execute(statements: List<String>) =
    createStatement().use { statement -> statements.forEach(statement::execute) }

internal fun Connection.texts(query: String): List<String> =
    createStatement().use { statement ->
        val rows = statement.executeQuery(query)
        buildList {
            while (rows.next()) {
                add(rows.getString(1))
            }
        }
    }
