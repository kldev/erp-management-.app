package erp.purchasing.application;

import erp.purchasing.domain.PurchaseOrder;
import erp.shared.application.Today;
import erp.shared.domain.ExchangeRate;
import erp.shared.domain.Money;
import erp.tax.ExchangeRates;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Says in advance whether the author may approve. Only the approval itself decides. */
@Component
public class ApprovalForecast {

    private final ApprovalLimit limit;
    private final ExchangeRates exchangeRates;
    private final Today today;

    ApprovalForecast(ApprovalLimit limit, ExchangeRates exchangeRates, Today today) {
        this.limit = limit;
        this.exchangeRates = exchangeRates;
        this.today = today;
    }

    /** Empty when it is not known, because there is no exchange rate for today. */
    public Optional<Boolean> needsAnotherPerson(PurchaseOrder purchase) {
        return needsAnotherPerson(purchase.netTotal(), purchase.exchangeRate());
    }

    /** Before the submission there is no rate, so the one for today has to do. */
    Optional<Boolean> needsAnotherPerson(Money netTotal, ExchangeRate fixed) {
        var rate =
                Optional.ofNullable(fixed)
                        .or(() -> exchangeRates.forDocumentsOf(today.date(), netTotal.currency()));
        return PurchaseOrder.inPln(netTotal, rate.orElse(null))
                .map(inPln -> PurchaseOrder.needsAnotherPerson(inPln, limit.forAuthor()));
    }
}
