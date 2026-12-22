package erp.tax.application;

import erp.shared.application.Actor;
import erp.shared.application.Today;
import erp.shared.application.WriteSession;
import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import erp.tax.application.NationalBank.NoRatesException;
import erp.tax.domain.PublishedRates;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** Makes sure that today's documents have an exchange rate. */
@Service
public class KeepExchangeRates {

    private final SavedExchangeRates saved;
    private final NationalBank bank;
    private final WriteSession writeSession;
    private final Today today;

    KeepExchangeRates(
            SavedExchangeRates saved, NationalBank bank, WriteSession writeSession, Today today) {
        this.saved = saved;
        this.bank = bank;
        this.writeSession = writeSession;
        this.today = today;
    }

    /**
     * Returns the rate only when it was missing until now.
     *
     * @throws NoRatesException when the bank gives none
     */
    public Optional<ExchangeRate> handle() {
        var day = today.date();
        if (saved.find(day, Currency.EUR).isPresent()) {
            return Optional.empty();
        }
        // All tables before today are already published, so the last of them is the right one.
        var rate = ask(day);
        Actor.<Void, RuntimeException>callAs(
                Actor.SYSTEM,
                () ->
                        writeSession.execute(() -> {
                            saved.save(day, rate);
                            return null;
                        }));
        return Optional.of(rate);
    }

    private ExchangeRate ask(LocalDate day) {
        var published =
                bank.published(Currency.EUR, PublishedRates.firstDay(day), day.minusDays(1));
        return new PublishedRates(published)
                .forDocumentsOf(day)
                .orElseThrow(() -> new NoRatesException("No table before " + day, null));
    }
}
