package erp.tax.application;

import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import java.time.LocalDate;
import java.util.Optional;

public interface SavedExchangeRates {

    Optional<ExchangeRate> find(LocalDate documentDay, Currency currency);

    /** Does nothing when the day already has a rate. */
    void save(LocalDate documentDay, ExchangeRate rate);
}
