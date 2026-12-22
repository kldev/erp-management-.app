package erp.tax.application;

import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import erp.tax.ExchangeRates;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
class FindExchangeRate implements ExchangeRates {

    private final SavedExchangeRates saved;

    FindExchangeRate(SavedExchangeRates saved) {
        this.saved = saved;
    }

    @Override
    public Optional<ExchangeRate> forDocumentsOf(LocalDate day, Currency currency) {
        return currency == Currency.PLN ? Optional.empty() : saved.find(day, currency);
    }
}
