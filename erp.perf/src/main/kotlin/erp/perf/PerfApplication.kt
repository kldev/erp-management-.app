package erp.perf

import java.nio.file.Path
import java.sql.SQLException
import java.time.Duration
import java.time.Instant
import kotlin.system.exitProcess
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder

private val LOCAL_SETTINGS = Path.of("../infrastructure/.env")

/** The same cost as in the API. */
private const val PASSWORD_STRENGTH = 12

fun main(arguments: Array<String>) {
    if (arguments.any { it == "--help" || it == "-h" }) {
        println(Sizes.USAGE)
        return
    }
    try {
        fill(Settings.load(LOCAL_SETTINGS, System.getenv()), Sizes.parse(arguments), ::println)
    } catch (e: PerfException) {
        System.err.println(e.message)
        exitProcess(1)
    } catch (e: SQLException) {
        System.err.println("The database refused, nothing was saved: ${e.message}")
        exitProcess(1)
    }
}

fun fill(settings: Settings, sizes: Sizes, report: (String) -> Unit) {
    val started = Instant.now()
    fun seconds() = "%.1f s".format(Duration.between(started, Instant.now()).toMillis() / 1000.0)

    val database = Database(settings)
    report("Database: ${settings.databaseUrl}")
    database.migrate()
    database.load { connection ->
        report("Making the data")
        val dice = Dice(sizes.seed, started)
        val basics = Basics(sizes, dice, started.day)
        val documents = Documents(sizes, dice, basics)
        // One hash for everybody: each takes a quarter of a second on purpose.
        val hash = BCryptPasswordEncoder(PASSWORD_STRENGTH).encode(settings.password)!!
        report("Writing, after ${seconds()}")
        val rows = Load(basics, documents, dice, hash, report).run(connection)
        report("Saving %,d rows, after %s".format(rows, seconds()))
    }
    database.analyze()
    report("Ready in ${seconds()}. The administrator is user01@example.com")
}
