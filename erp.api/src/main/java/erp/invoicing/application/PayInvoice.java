package erp.invoicing.application;

import erp.invoicing.domain.Invoice;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** The whole invoice is paid at once. */
@Service
public class PayInvoice {

    private final Invoices invoices;
    private final AggregateChange change;

    PayInvoice(Invoices invoices, AggregateChange change) {
        this.invoices = invoices;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> invoices.find(id),
                Invoice::pay,
                invoice -> invoices.savePaid(invoice, version));
    }
}
