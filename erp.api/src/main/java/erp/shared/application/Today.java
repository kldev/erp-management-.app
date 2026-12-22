package erp.shared.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/** The date of documents is the day in Poland, whatever the time zone of the server. */
@Component
public class Today {

    private static final ZoneId POLAND = ZoneId.of("Europe/Warsaw");

    private final Clock clock;

    public Today() {
        this(Clock.systemUTC());
    }

    Today(Clock clock) {
        this.clock = clock;
    }

    public LocalDate date() {
        return LocalDate.ofInstant(clock.instant(), POLAND);
    }
}
