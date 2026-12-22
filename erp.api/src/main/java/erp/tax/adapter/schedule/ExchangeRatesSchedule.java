package erp.tax.adapter.schedule;

import erp.tax.application.KeepExchangeRates;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Looks for a missing rate at the start and then again and again, which also catches the new day
 * and repeats a failed try. The application works without the rate, only not in EUR.
 */
@Configuration
@EnableScheduling
class ExchangeRatesSchedule {

    private static final Logger log = LoggerFactory.getLogger(ExchangeRatesSchedule.class);

    private final KeepExchangeRates keepExchangeRates;
    private volatile boolean failing;

    ExchangeRatesSchedule(KeepExchangeRates keepExchangeRates) {
        this.keepExchangeRates = keepExchangeRates;
    }

    @Scheduled(
            initialDelayString = "${erp.exchange-rates.first-check-after}",
            fixedDelayString = "${erp.exchange-rates.check-every}")
    void check() {
        try {
            keepExchangeRates
                    .handle()
                    .ifPresent(rate ->
                            log.info(
                                    "1 {} = {} PLN for documents of today, table {}",
                                    rate.currency(),
                                    rate.rate(),
                                    rate.table()));
            failing = false;
        } catch (RuntimeException e) {
            // Only the first one in a row, or a long failure would fill the log.
            if (failing) {
                log.debug("Still no exchange rate for today", e);
            } else {
                log.warn("No exchange rate for today, trying again until it is there", e);
            }
            failing = true;
        }
    }
}
