package erp.perf

import java.time.Instant
import java.time.LocalDate
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class ValuesTest {

    @Test
    fun roundsHalvesUp() {
        assertThat(Money(1050).percent(23).cents).isEqualTo(242) // 241.5
        assertThat(Money(999).times(3, 15).cents).isEqualTo(2547) // 2547.45
        assertThat(Money(5).toString()).isEqualTo("0.05")
    }

    @Test
    fun convertsAtTheRate() {
        val rate = Rate(43_000, "001/A/NBP/2026", LocalDate.of(2026, 1, 2))
        assertThat(rate.toPln(Money(20_910)).toString()).isEqualTo("899.13")
        assertThat(rate.fromPln(Money(89_913)).toString()).isEqualTo("209.10")
        assertThat(rate.text.toString()).isEqualTo("4.3000")
    }

    @Test
    fun makesIdentifiersThatKeepTheTime() {
        val at = Instant.parse("2026-03-01T10:00:00Z")
        val id = Dice(1, at).id(at)
        assertThat(id.version()).isEqualTo(7)
        assertThat(id.variant()).isEqualTo(2)
        assertThat(id.mostSignificantBits ushr 16).isEqualTo(at.toEpochMilli())
    }

    @Test
    fun givesEachPolishCompanyItsOwnCorrectNumber() {
        val numbers = (0 until 50_000).map { Basics.taxNumber("PL", it) }
        assertThat(numbers).doesNotHaveDuplicates()
        assertThat(numbers).allMatch { number ->
            val weights = listOf(6, 5, 7, 2, 3, 4, 5, 6, 7)
            number.length == 10 &&
                weights.indices.sumOf { weights[it] * (number[it] - '0') } % 11 == number[9] - '0'
        }
    }

    @Test
    fun keepsOnlyWhatChanged() {
        val changes =
            listOf(
                Triple("name", null, "a \"b\""),
                Triple("net", Money(100), Money(100)),
                Triple("vat", Money(23), Money(0)),
            )
        assertThat(json(changes))
            .isEqualTo(
                """{"name":{"old":null,"new":"a \"b\""},"vat":{"old":0.23,"new":0.00}}""",
            )
    }

    @Test
    fun readsSizes() {
        assertThat(Sizes.parse(arrayOf("--invoices=10", "--seed=7")))
            .isEqualTo(Sizes(invoices = 10, seed = 7))
        assertThatThrownBy { Sizes.parse(arrayOf("--orders=5")) }
            .isInstanceOf(PerfException::class.java)
            .hasMessageContaining("--orders=5")
        assertThatThrownBy { Sizes.parse(arrayOf("--users=3")) }
            .hasMessage("--users must be from 8 to 10000")
    }
}
