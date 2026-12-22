package erp.fakes.nbp;

import erp.fakes.Mode;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Average exchange rates in the format of api.nbp.pl, with the same refusals as plain text. */
@RestController
class NbpController {

    /** The documentation says 93, but the real service refuses only above this. */
    private static final int MAX_DAYS = 367;

    record Table(String table, String currency, String code, List<PublishedRate> rates) {}

    record Control(Mode mode) {}

    private final Clock clock;
    private final Duration slowAnswer;
    private final Duration noAnswer;
    private volatile Mode mode = Mode.OK;

    NbpController(
            Clock clock,
            @Value("${fakes.slow-answer}") Duration slowAnswer,
            @Value("${fakes.no-answer}") Duration noAnswer) {
        this.clock = clock;
        this.slowAnswer = slowAnswer;
        this.noAnswer = noAnswer;
    }

    @PutMapping("/control/nbp")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void control(@RequestBody Control control) {
        mode = control.mode() == null ? Mode.OK : control.mode();
    }

    @GetMapping({
        "/nbp/api/exchangerates/rates/a/{code}/{from}/{to}",
        "/nbp/api/exchangerates/rates/a/{code}/{from}/{to}/"
    })
    ResponseEntity<?> rates(
            @PathVariable String code, @PathVariable String from, @PathVariable String to)
            throws InterruptedException {
        return switch (mode) {
            case OK -> answer(code, from, to);
            case SLOW -> {
                Thread.sleep(slowAnswer);
                yield answer(code, from, to);
            }
            case ERROR -> text(HttpStatus.INTERNAL_SERVER_ERROR, "500 InternalServerError");
            case NO_ANSWER -> {
                Thread.sleep(noAnswer);
                yield text(HttpStatus.SERVICE_UNAVAILABLE, "503 ServiceUnavailable");
            }
            case NO_DATA -> noData();
        };
    }

    private ResponseEntity<?> answer(String code, String fromText, String toText) {
        LocalDate from;
        LocalDate to;
        try {
            from = LocalDate.parse(fromText);
            to = LocalDate.parse(toText);
        } catch (DateTimeParseException _) {
            return text(HttpStatus.NOT_FOUND, "404 NotFound");
        }
        if (to.isBefore(from) || to.isAfter(LocalDate.now(clock))) {
            return text(
                    HttpStatus.BAD_REQUEST,
                    "400 BadRequest - Błędny zakres dat / Invalid date range");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_DAYS) {
            return text(
                    HttpStatus.BAD_REQUEST,
                    "400 BadRequest - Przekroczony limit 367 dni / Limit of 367 days has been exceeded");
        }
        var rates = PublishedRate.between(from, to);
        return code.equalsIgnoreCase("eur") && !rates.isEmpty()
                ? ResponseEntity.ok()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(new Table("A", "euro", "EUR", rates))
                : noData();
    }

    private static ResponseEntity<?> noData() {
        return text(HttpStatus.NOT_FOUND, "404 NotFound - Not Found - Brak danych");
    }

    private static ResponseEntity<?> text(HttpStatus status, String text) {
        return ResponseEntity.status(status)
                .contentType(MediaType.parseMediaType("text/plain;charset=UTF-8"))
                .body(text);
    }
}
