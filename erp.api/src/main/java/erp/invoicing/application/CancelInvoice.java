package erp.invoicing.application;

import erp.invoicing.domain.Invoice;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** A sent invoice keeps its number. Its order may get another invoice. */
@Service
public class CancelInvoice {

    private final Invoices invoices;
    private final AggregateChange change;

    CancelInvoice(Invoices invoices, AggregateChange change) {
        this.invoices = invoices;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> invoices.find(id),
                Invoice::cancel,
                invoice -> invoices.saveCancelled(invoice, version));
    }
}
