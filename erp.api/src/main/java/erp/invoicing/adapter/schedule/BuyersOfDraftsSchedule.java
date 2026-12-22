package erp.invoicing.adapter.schedule;

import erp.invoicing.application.CheckBuyersOfDrafts;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** A failure of VIES is handled for each number, so only the database may fail here. */
@Component
class BuyersOfDraftsSchedule {

    private static final Logger log = LoggerFactory.getLogger(BuyersOfDraftsSchedule.class);

    private final CheckBuyersOfDrafts checkBuyersOfDrafts;
    private final AtomicBoolean running = new AtomicBoolean();
    private volatile boolean failing;

    BuyersOfDraftsSchedule(CheckBuyersOfDrafts checkBuyersOfDrafts) {
        this.checkBuyersOfDrafts = checkBuyersOfDrafts;
    }

    /**
     * At a fixed rate each run has its own virtual thread. With a fixed delay all jobs share one,
     * and a silent VIES would hold up the exchange rate.
     */
    @Scheduled(
            initialDelayString = "${erp.vat-numbers.first-check-after}",
            fixedRateString = "${erp.vat-numbers.check-every}")
    void check() {
        // The previous run may still wait for VIES.
        if (!running.compareAndSet(false, true)) {
            return;
        }
        try {
            checkBuyersOfDrafts.handle();
            failing = false;
        } catch (RuntimeException e) {
            // Only the first one in a row, or a long failure would fill the log.
            if (failing) {
                log.debug("Still cannot look for VAT numbers to check", e);
            } else {
                log.warn("Cannot look for VAT numbers to check, trying again", e);
            }
            failing = true;
        } finally {
            running.set(false);
        }
    }
}
