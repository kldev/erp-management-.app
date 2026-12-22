package erp.shared.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TodayTest {

    /** Poland is one hour ahead of UTC in winter and two in summer. */
    @ParameterizedTest
    @CsvSource({
        "2026-12-31T22:59:59Z, 2026-12-31",
        "2026-12-31T23:00:00Z, 2027-01-01",
        "2026-07-01T21:59:59Z, 2026-07-01",
        "2026-07-01T22:00:00Z, 2026-07-02",
    })
    void isTheDayInPoland(Instant now, LocalDate date) {
        assertThat(new Today(Clock.fixed(now, ZoneOffset.UTC)).date()).isEqualTo(date);
    }
}
