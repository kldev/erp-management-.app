package erp.perf

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What the documents need first: people, the catalog, customers, suppliers and exchange rates. */
class Basics(
    private val sizes: Sizes,
    private val dice: Dice,
    today: LocalDate,
    private val administrator: String,
) {

    val first: LocalDate = today.minusDays(sizes.days.toLong())
    private val opening = first.atTime(Dice.OPENING).atZone(WARSAW).toInstant()

    val users = List(sizes.users, ::user)
    val categories =
        List((sizes.products / 2_500).coerceIn(5, 500)) {
            val name = "${GOODS[it % GOODS.size]} – seria ${it / GOODS.size + 1}"
            val at = earlier(400..500)
            Category(dice.id(at), name, at, dice.of(with("warehouse")))
        }
    val products = List(sizes.products, ::product)
    val customers = List(sizes.customers) { partner(it, "sales", company = dice.chance(75.0)) }
    val suppliers = List(sizes.suppliers) { partner(it, "purchasing", company = true) }
    val rates: Map<LocalDate, Rate> = rates(today)

    /** The administrator can do everything, but in this data everybody does the own work. */
    fun with(role: String) = users.filter { role in it.roles }

    private fun user(index: Int): User {
        val at = earlier(500..600)
        val name = "${FIRST_NAMES[index % FIRST_NAMES.size]} ${dice.of(LAST_NAMES)}"
        val roles = ROLES.getOrElse(index) { MORE_ROLES[index % MORE_ROLES.size] }
        if (index == 0) {
            return User(dice.id(at), administrator, "Administrator", roles, at)
        }
        val login = "user%02d@example.com".format(index + 1)
        return User(dice.id(at), login, name, roles, at)
    }

    private fun product(index: Int): Product {
        val at = earlier(1..399)
        val category = categories[index % categories.size]
        val goods = category.name.substringBefore(" –")
        val cost = Money(dice.number(200..90_000).toLong())
        return Product(
            dice.id(at),
            "P-%07d".format(index + 1),
            "$goods ${dice.of(MODELS)} ${dice.of(COLORS)} ${index + 1}",
            category,
            price = cost.percent(dice.number(115..180)),
            cost,
            vat = if (dice.chance(85.0)) Vat.STANDARD else dice.of(Vat.entries),
            lowStockThreshold = if (dice.chance(40.0)) dice.number(5..20) else 0,
            active = dice.chance(97.0),
            at,
            dice.of(with("warehouse")),
        )
    }

    private fun partner(index: Int, role: String, company: Boolean): Partner {
        val at = earlier(1..399)
        val abroad = company && dice.chance(15.0)
        val city = dice.of(if (abroad) FOREIGN_CITIES else POLISH_CITIES)
        val name =
            when {
                !company -> "${dice.of(FIRST_NAMES)} ${dice.of(LAST_NAMES)}"
                abroad -> "${dice.of(FOREIGN_FIRMS)} ${dice.of(LAST_NAMES)} ${index + 1}"
                else -> "${dice.of(POLISH_FIRMS)} ${dice.of(LAST_NAMES)} ${index + 1} Sp. z o.o."
            }
        return Partner(
            dice.id(at),
            name,
            if (company) taxNumber(city.country, index) else null,
            "$role${index + 1}@example.com",
            "+48 %03d %03d %03d".format(500 + index % 300, index / 1000 % 1000, index % 1000),
            Address(
                "${dice.of(STREETS)} ${dice.number(1..180)}",
                city.postalCode,
                city.name,
                city.country,
            ),
            active = dice.chance(97.0),
            at,
            dice.of(with(role)),
        )
    }

    /** One for every day, from the last working day before it. */
    private fun rates(today: LocalDate): Map<LocalDate, Rate> {
        var value = 43_000L
        var year = 0
        var table = 0
        val published = mutableListOf<Rate>()
        var day = first.minusDays(7)
        val rates = mutableMapOf<LocalDate, Rate>()
        while (day <= today) {
            if (published.isNotEmpty() && day >= first) {
                rates[day] = published.last()
            }
            if (day.year != year) {
                year = day.year
                table = day.dayOfYear * 5 / 7
            }
            if (day.dayOfWeek < DayOfWeek.SATURDAY) {
                table++
                value = (value + dice.number(-200..200)).coerceIn(41_000, 45_000)
                published += Rate(value, "%03d/A/NBP/%d".format(table, year), day)
            }
            day = day.plusDays(1)
        }
        return rates
    }

    private fun earlier(days: IntRange): Instant =
        opening
            .minus(dice.number(days).toLong(), ChronoUnit.DAYS)
            .plusSeconds(dice.number(0..30_000).toLong())

    companion object {
        /** Unique for each index, in a format that the API accepts. */
        fun taxNumber(country: String, index: Int): String =
            when (country) {
                "PL" -> polishNumber(index)
                // Nobody issues them so regularly, but only the length counts.
                "DE",
                "LT" -> "%09d".format(100_000_000 + index)
                "CZ" -> "%08d".format(10_000_000 + index)
                "SK" -> "%010d".format(2_000_000_000 + index)
                else -> error("No format for $country")
            }

        /** The remainder 10 never equals a digit, so such numbers are left out. */
        private fun polishNumber(index: Int): String {
            // Of every ten numbers in a row at most one has the remainder 10.
            return (0..9)
                .asSequence()
                .map { "%09d".format(100_000_000 + index * 10 + it) }
                .map { digits ->
                    digits to digits.indices.sumOf { WEIGHTS[it] * (digits[it] - '0') } % 11
                }
                .first { (_, check) -> check < 10 }
                .let { (digits, check) -> digits + check }
        }

        private val WEIGHTS = listOf(6, 5, 7, 2, 3, 4, 5, 6, 7)

        private val ROLES =
            listOf(
                listOf("administrator"),
                listOf("sales"),
                listOf("warehouse"),
                listOf("purchasing"),
                listOf("purchasing"),
                listOf("finance"),
                listOf("hr"),
                listOf("sales", "finance"),
            )
        private val MORE_ROLES =
            listOf("sales", "sales", "warehouse", "purchasing", "finance").map(::listOf)

        private class City(val name: String, val postalCode: String, val country: String)

        private val POLISH_CITIES =
            listOf(
                City("Kraków", "31-147", "PL"),
                City("Warszawa", "00-950", "PL"),
                City("Łódź", "90-001", "PL"),
                City("Gdańsk", "80-001", "PL"),
                City("Poznań", "60-101", "PL"),
                City("Wrocław", "50-001", "PL"),
                City("Rzeszów", "35-001", "PL"),
            )
        private val FOREIGN_CITIES =
            listOf(
                City("Berlin", "10115", "DE"),
                City("Hamburg", "20095", "DE"),
                City("Praha", "110 00", "CZ"),
                City("Bratislava", "811 01", "SK"),
                City("Vilnius", "01100", "LT"),
            )
        private val GOODS =
            listOf("Krzesło", "Biurko", "Lampa", "Regał", "Szafa", "Fotel", "Stół", "Kontener")
        private val MODELS = listOf("Alfa", "Delta", "Orion", "Nova", "Zefir", "Tatra", "Wisła")
        private val COLORS = listOf("czarny", "biały", "dąb", "orzech", "szary", "zielony")
        private val FIRST_NAMES =
            listOf("Anna", "Piotr", "Olga", "Jan", "Ewa", "Marek", "Zofia", "Adam", "Łucja")
        private val LAST_NAMES =
            listOf("Nowak", "Wrona", "Sowa", "Zięba", "Lis", "Król", "Dudek", "Gil", "Żuk")
        private val POLISH_FIRMS = listOf("Biuro", "Hotel", "Szkoła", "Pracownia", "Meble")
        private val FOREIGN_FIRMS = listOf("Büro", "Office", "Kancelář", "Studio")
        private val STREETS = listOf("Długa", "Lipowa", "Jasna", "Polna", "Szkolna", "Główna")
    }
}
