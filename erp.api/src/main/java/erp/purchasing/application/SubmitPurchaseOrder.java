package erp.purchasing.application;

import erp.shared.application.AggregateChange;
import erp.shared.application.Today;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import erp.tax.ExchangeRates;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** From now on the content and the exchange rate are fixed, and it waits for an approval. */
@Service
public class SubmitPurchaseOrder {

    private final PurchaseOrders purchases;
    private final PurchaseReferences references;
    private final ExchangeRates exchangeRates;
    private final Today today;
    private final AggregateChange change;

    SubmitPurchaseOrder(
            PurchaseOrders purchases,
            PurchaseReferences references,
            ExchangeRates exchangeRates,
            Today today,
            AggregateChange change) {
        this.purchases = purchases;
        this.references = references;
        this.exchangeRates = exchangeRates;
        this.today = today;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> purchases.find(id),
                purchase ->
                        purchase.submit(
                                references.supplierOf(purchase),
                                references.productsOf(purchase),
                                exchangeRates.forDocumentsOf(today.date(), purchase.currency())),
                purchase -> purchases.saveSubmitted(purchase, version));
    }
}
