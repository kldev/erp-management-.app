package erp.tax.application;

import erp.shared.application.Actor;
import erp.shared.application.Today;
import erp.shared.application.WriteSession;
import erp.shared.domain.TaxNumber;
import erp.tax.VatNumberCheck;
import erp.tax.VatNumbers;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Gatherers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
class CheckVatNumbers implements VatNumbers {

    /** Enough for our numbers and too little to bother a public service. */
    private static final int AT_ONCE = 5;

    /** The rest waits for the next call, so one call never takes long. */
    private static final int AT_MOST = 100;

    private static final Logger log = LoggerFactory.getLogger(CheckVatNumbers.class);

    private final SavedVatNumberChecks saved;
    private final VatNumberRegister register;
    private final WriteSession writeSession;
    private final Today today;
    private final Duration askAgainAfter;

    /** When a number without an answer may be asked about again. Lost with the program. */
    private final Map<TaxNumber, Instant> unanswered = new ConcurrentHashMap<>();

    CheckVatNumbers(
            SavedVatNumberChecks saved,
            VatNumberRegister register,
            WriteSession writeSession,
            Today today,
            @Value("${erp.vat-numbers.ask-again-after}") Duration askAgainAfter) {
        this.saved = saved;
        this.register = register;
        this.writeSession = writeSession;
        this.today = today;
        this.askAgainAfter = askAgainAfter;
    }

    @Override
    public Optional<VatNumberCheck> find(LocalDate day, TaxNumber number) {
        return Optional.ofNullable(saved.find(day, List.of(number)).get(number));
    }

    @Override
    public void confirm(LocalDate day, TaxNumber number, String note) {
        saved.confirm(day, number, note);
    }

    @Override
    public void check(Collection<TaxNumber> numbers) {
        var day = today.date();
        var now = Instant.now();
        var known = saved.find(day, numbers).keySet();
        // Each number is asked about and saved in its own virtual thread, so a silent one holds up
        // only the next numbers, and not longer than the limit of one answer.
        numbers.stream()
                .distinct()
                .filter(number -> !known.contains(number))
                .filter(number -> !unanswered.getOrDefault(number, Instant.MIN).isAfter(now))
                .limit(AT_MOST)
                .gather(
                        Gatherers.mapConcurrent(
                                AT_ONCE,
                                number -> {
                                    check(day, number);
                                    return number;
                                }))
                .forEach(_ -> {});
    }

    /** Never throws, because that would also stop the questions about other numbers. */
    private void check(LocalDate day, TaxNumber number) {
        try {
            var valid = register.isValid(number);
            Actor.<Void, RuntimeException>callAs(
                    Actor.SYSTEM,
                    () ->
                            writeSession.execute(() -> {
                                saved.save(day, number, valid);
                                return null;
                            }));
            unanswered.remove(number);
            log.info("VAT number {} is {}", masked(number), valid ? "valid" : "not valid");
        } catch (RuntimeException e) {
            // Only the first one in a row, or a long failure would fill the log.
            if (unanswered.put(number, Instant.now().plus(askAgainAfter)) == null) {
                log.warn("VAT number {} not checked, trying again", masked(number), e);
            } else {
                log.debug("VAT number {} still not checked", masked(number), e);
            }
        }
    }

    /** Enough to find the customer, but not a list of customers in the log. */
    private static String masked(TaxNumber number) {
        var text = number.number();
        return number.country().value() + " …" + text.substring(Math.max(0, text.length() - 3));
    }
}
