package erp.perf

import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

/** Something the person who runs the program can fix. Shown without a stack trace. */
class PerfException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/** The passwords have the same names as in the API, so both can use one file. */
class Settings(
    val databaseUrl: String,
    val ownerPassword: String,
    /** The same person as the first one that the API creates. */
    val administrator: String,
    val administratorPassword: String,
    /** Of all the other people. */
    val password: String,
    val migrations: Path,
) {
    companion object {
        /** The environment wins with the file, which does not have to exist. */
        fun load(file: Path, environment: Map<String, String>): Settings {
            val values = mutableMapOf<String, String>()
            if (Files.exists(file)) {
                val properties = Properties()
                Files.newBufferedReader(file).use(properties::load)
                properties.forEach { (name, value) -> values[name as String] = value as String }
            }
            return from(values + environment)
        }

        fun from(values: Map<String, String>): Settings {
            fun required(name: String) =
                values[name]?.trim()?.ifEmpty { null }
                    ?: throw PerfException("Missing setting $name")
            val host = values["DB_HOST"] ?: "127.0.0.1"
            val port = values["DB_PORT"] ?: "7499"
            // DB_NAME is left out on purpose: in the shared file it is the database people work in.
            val name = values["PERF_DB_NAME"] ?: "erp_perf"
            return Settings(
                "jdbc:postgresql://$host:$port/$name",
                required("DB_OWNER_PASSWORD"),
                values["ERP_ADMIN_EMAIL"] ?: "admin@local.io",
                values["ERP_ADMIN_PASSWORD"] ?: required("ERP_SEED_PASSWORD"),
                required("ERP_SEED_PASSWORD"),
                Path.of(
                    values["PERF_MIGRATIONS"] ?: "../erp.api/src/main/resources/db/migration",
                ),
            )
        }
    }
}
