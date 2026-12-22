package erp.perf

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import kotlin.random.Random

val WARSAW: ZoneId = ZoneId.of("Europe/Warsaw")

val Instant.day: LocalDate
    get() = atZone(WARSAW).toLocalDate()

/** Hundredths of PLN or EUR. */
@JvmInline
value class Money(val cents: Long) {
    operator fun plus(other: Money) = Money(cents + other.cents)

    /** After a discount in whole percents. Rounded once, halves up, as in the API. */
    fun times(quantity: Int, discount: Int = 0) =
        Money(divideHalfUp(cents * quantity * (100 - discount), 100))

    fun percent(rate: Int) = Money(divideHalfUp(cents * rate, 100))

    override fun toString() = "${cents / 100}.${"%02d".format(cents % 100)}"
}

fun Iterable<Money>.sum() = Money(sumOf(Money::cents))

/** How many PLN one EUR costs, in ten-thousandths. */
class Rate(val value: Long, val table: String, val publishedOn: LocalDate) {
    fun toPln(amount: Money) = Money(divideHalfUp(amount.cents * value, SCALE))

    fun fromPln(amount: Money) = Money(divideHalfUp(amount.cents * SCALE, value))

    /** The number alone. */
    val text = Decimal("${value / SCALE}.${"%04d".format(value % SCALE)}")

    private companion object {
        const val SCALE = 10_000L
    }
}

/** A number that is already written down, so JSON does not put it in quotes. */
@JvmInline
value class Decimal(private val text: String) {
    override fun toString() = text
}

fun divideHalfUp(value: Long, by: Long) = (2 * value + by) / (2 * by)

/** Everything random comes from one seed. */
class Dice(seed: Long, private val now: Instant) {
    private val random = Random(seed)

    fun chance(percent: Double) = random.nextDouble(100.0) < percent

    fun number(range: IntRange) = random.nextInt(range.first, range.last + 1)

    fun <T> of(items: List<T>): T = items[random.nextInt(items.size)]

    fun bytes(size: Int) = random.nextBytes(size)

    fun <T> shuffled(items: List<T>) = items.shuffled(random)

    /** Most of the choices fall on the first fifth, as with real products and customers. */
    fun popular(size: Int): Int {
        val some = if (chance(70.0)) maxOf(1, size / 5) else size
        return random.nextInt(some)
    }

    /** Version 7, as in the API: the time comes first, so new rows go to the end of an index. */
    fun id(at: Instant): UUID {
        val high = (at.toEpochMilli() shl 16) or 0x7000L or random.nextLong(0x1000)
        val low = Long.MIN_VALUE or (random.nextLong() ushr 2)
        return UUID(high, low)
    }

    /** In working hours and mostly on weekdays, never in the future. */
    fun moment(first: LocalDate, days: Int): Instant {
        while (true) {
            val day = first.plusDays(random.nextInt(days + 1).toLong())
            if (day.dayOfWeek >= DayOfWeek.SATURDAY && !chance(10.0)) {
                continue
            }
            val at = day.atTime(OPENING).atZone(WARSAW).toInstant().plusSeconds(seconds(10))
            if (at <= now) {
                return at
            }
        }
    }

    /** Some time later, or nothing when that has not come yet. */
    fun later(at: Instant, hours: IntRange): Instant? =
        at.plusSeconds(hours.first * 3600L + seconds(hours.last - hours.first)).takeIf { it <= now }

    private fun seconds(hours: Int) = random.nextInt(1, hours * 3600 + 1).toLong()

    companion object {
        val OPENING: LocalTime = LocalTime.of(7, 0)
    }
}
