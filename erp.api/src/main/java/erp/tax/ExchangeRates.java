package erp.tax;

import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import java.time.LocalDate;
import java.util.Optional;

/** The only source of exchange rates for documents of other modules. */
public interface ExchangeRates {

    /**
     * The rate for documents of this day: the last one published before it. Only reads what is
     * already saved, so it never waits for the bank. An older rate is not given instead. PLN never
     * has one.
     */
    Optional<ExchangeRate> forDocumentsOf(LocalDate day, Currency currency);
}
