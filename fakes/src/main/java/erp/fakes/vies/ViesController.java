package erp.fakes.vies;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Checks EU VAT numbers in the format of VIES. A number that ends with 6 is not valid and every
 * other one is, so the answer can be seen in the number.
 */
@RestController
class ViesController {

    /** Greece is EL here, and Northern Ireland has its own prefix. */
    private static final Set<String> COUNTRIES =
            Set.of(
                    "AT", "BE", "BG", "CY", "CZ", "DE", "DK", "EE", "EL", "ES", "FI", "FR", "HR",
                    "HU", "IE", "IT", "LT", "LU", "LV", "MT", "NL", "PL", "PT", "RO", "SE", "SI",
                    "SK", "XI");

    enum Mode {
        @JsonProperty("ok")
        OK,
        /** A correct answer after a few seconds. */
        @JsonProperty("slow")
        SLOW,
        @JsonProperty("error")
        ERROR,
        /** Keeps the connection open and says nothing. */
        @JsonProperty("no_answer")
        NO_ANSWER,
        /** The country of the number does not answer, which VIES reports with the status 200. */
        @JsonProperty("unavailable")
        UNAVAILABLE
    }

    record Control(Mode mode) {}

    record Question(String countryCode, String vatNumber) {}

    record Answer(
            String countryCode,
            String vatNumber,
            Instant requestDate,
            boolean valid,
            String requestIdentifier,
            String name,
            String address) {}

    record Failure(boolean actionSucceed, List<Reason> errorWrappers) {}

    record Reason(String error) {}

    private final Clock clock;
    private final Duration slowAnswer;
    private final Duration noAnswer;
    private volatile Mode mode = Mode.OK;

    ViesController(
            Clock clock,
            @Value("${fakes.slow-answer}") Duration slowAnswer,
            @Value("${fakes.no-answer}") Duration noAnswer) {
        this.clock = clock;
        this.slowAnswer = slowAnswer;
        this.noAnswer = noAnswer;
    }

    @PutMapping("/control/vies")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void control(@RequestBody Control control) {
        mode = control.mode() == null ? Mode.OK : control.mode();
    }

    @PostMapping("/vies/check-vat-number")
    ResponseEntity<?> check(@RequestBody Question question) throws InterruptedException {
        return switch (mode) {
            case OK -> answer(question);
            case SLOW -> {
                Thread.sleep(slowAnswer);
                yield answer(question);
            }
            case ERROR -> failure(HttpStatus.INTERNAL_SERVER_ERROR, "VOW-ERR-1");
            case NO_ANSWER -> {
                Thread.sleep(noAnswer);
                yield failure(HttpStatus.SERVICE_UNAVAILABLE, "TIMEOUT");
            }
            case UNAVAILABLE -> failure(HttpStatus.OK, "MS_UNAVAILABLE");
        };
    }

    private ResponseEntity<?> answer(Question question) {
        var country = question.countryCode();
        var number = question.vatNumber();
        if (country == null || number == null) {
            return failure(HttpStatus.INTERNAL_SERVER_ERROR, "VOW-ERR-1");
        }
        if (country.isBlank() || number.isBlank()) {
            return failure(HttpStatus.BAD_REQUEST, "VOW-ERR-11");
        }
        if (!COUNTRIES.contains(country)) {
            return failure(HttpStatus.OK, "INVALID_INPUT");
        }
        return ResponseEntity.ok(
                new Answer(
                        country,
                        number,
                        clock.instant().truncatedTo(ChronoUnit.MILLIS),
                        !number.endsWith("6"),
                        "",
                        "---",
                        "---"));
    }

    private static ResponseEntity<?> failure(HttpStatus status, String error) {
        return ResponseEntity.status(status).body(new Failure(false, List.of(new Reason(error))));
    }
}
