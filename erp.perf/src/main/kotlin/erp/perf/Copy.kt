package erp.perf

import java.sql.Connection
import java.time.Duration
import org.postgresql.PGConnection

/** Sends rows with COPY, which is many times faster than INSERT, also than a batch of them. */
class Copy(connection: Connection, private val report: (String) -> Unit) {

    private val api = connection.unwrap(PGConnection::class.java).copyAPI

    var total = 0L
        private set

    fun <T> rows(table: String, columns: String, items: Sequence<T>, row: Row.(T) -> Unit) {
        val started = System.nanoTime()
        val copy = api.copyIn("copy $table ($columns) from stdin")
        val text = Row()
        fun send() {
            val bytes = text.take()
            copy.writeToCopy(bytes, 0, bytes.size)
        }
        try {
            for (item in items) {
                text.row(item)
                text.end()
                if (text.isLong()) {
                    send()
                }
            }
            send()
            val count = copy.endCopy()
            total += count
            val time = Duration.ofNanos(System.nanoTime() - started).toMillis() / 1000.0
            report("  %-24s %,12d rows %7.1f s".format(table, count, time))
        } finally {
            if (copy.isActive) {
                copy.cancelCopy()
            }
        }
    }

    fun <T> rows(table: String, columns: String, items: Iterable<T>, row: Row.(T) -> Unit) =
        rows(table, columns, items.asSequence(), row)
}

/** Rows in the text format of COPY: a tab between values, and \N for a null. */
class Row {
    private val text = StringBuilder(LONG + 10_000)
    private var first = true

    fun add(vararg values: Any?) = values.forEach(::add)

    fun add(value: Any?) {
        if (!first) {
            text.append('\t')
        }
        first = false
        when (value) {
            null -> text.append("\\N")
            is ByteArray -> text.append("\\\\x").append(value.toHexString())
            is String -> escape(value)
            else -> text.append(value)
        }
    }

    private fun escape(value: String) {
        for (char in value) {
            when (char) {
                '\\' -> text.append("\\\\")
                '\t' -> text.append("\\t")
                '\n' -> text.append("\\n")
                '\r' -> text.append("\\r")
                else -> text.append(char)
            }
        }
    }

    internal fun end() {
        text.append('\n')
        first = true
    }

    internal fun isLong() = text.length > LONG

    internal fun take(): ByteArray = text.toString().toByteArray().also { text.setLength(0) }

    private companion object {
        const val LONG = 256 * 1024
    }
}
