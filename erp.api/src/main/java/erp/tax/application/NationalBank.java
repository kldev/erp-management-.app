package erp.tax.application;

import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import java.time.LocalDate;
import java.util.List;

public interface NationalBank {

    /** No answer, a refusal or an answer that makes no sense. It is worth trying again. */
    class NoRatesException extends RuntimeException {

        public NoRatesException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /**
     * Average rates published in these days, both included. Waits for another company, so it must
     * not be called in a transaction.
     */
    List<ExchangeRate> published(Currency currency, LocalDate from, LocalDate to);
}
