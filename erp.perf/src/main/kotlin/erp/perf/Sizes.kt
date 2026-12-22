package erp.perf

/**
 * How much to make. Everything not listed here, e.g. stock movements, follows from the documents.
 */
data class Sizes(
    val invoices: Int = 100_000,
    val products: Int = 500_000,
    val suppliers: Int = 5_000,
    val users: Int = 50,
    val customers: Int = 20_000,
    val purchases: Int = 40_000,
    /** The documents are spread over so many days, up to now. */
    val days: Int = 730,
    /** The same seed on the same day gives similar data again. */
    val seed: Long = 1,
) {
    init {
        val limits =
            listOf(
                Triple("invoices", invoices, 1..5_000_000),
                Triple("products", products, 100..5_000_000),
                Triple("suppliers", suppliers, 1..1_000_000),
                // Every role is needed, and a large purchase is approved by somebody else.
                Triple("users", users, 8..10_000),
                Triple("customers", customers, 10..5_000_000),
                Triple("purchases", purchases, 1..5_000_000),
                Triple("days", days, 30..3650),
            )
        for ((name, value, range) in limits) {
            if (value !in range) {
                throw PerfException("--$name must be from ${range.first} to ${range.last}")
            }
        }
    }

    companion object {
        const val USAGE =
            """Fills an empty database with made-up data for measuring performance.

  --invoices=100000 --products=500000 --suppliers=5000 --users=50
  --customers=20000 --purchases=40000 --days=730 --seed=1"""

        fun parse(arguments: Array<String>): Sizes =
            arguments.fold(Sizes()) { sizes, argument ->
                val (name, text) =
                    Regex("--([a-z]+)=(\\d{1,9})").matchEntire(argument)?.destructured
                        ?: throw PerfException("Unknown option: $argument\n\n$USAGE")
                val value = text.toInt()
                when (name) {
                    "invoices" -> sizes.copy(invoices = value)
                    "products" -> sizes.copy(products = value)
                    "suppliers" -> sizes.copy(suppliers = value)
                    "users" -> sizes.copy(users = value)
                    "customers" -> sizes.copy(customers = value)
                    "purchases" -> sizes.copy(purchases = value)
                    "days" -> sizes.copy(days = value)
                    "seed" -> sizes.copy(seed = value.toLong())
                    else -> throw PerfException("Unknown option: $argument\n\n$USAGE")
                }
            }
    }
}
