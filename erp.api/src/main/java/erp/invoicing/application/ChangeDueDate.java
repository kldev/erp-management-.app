package erp.invoicing.application;

import erp.invoicing.domain.DueDate;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Works for every draft, and is the only change of one made from an order. */
@Service
public class ChangeDueDate {

    private final Invoices invoices;
    private final AggregateChange change;

    ChangeDueDate(Invoices invoices, AggregateChange change) {
        this.invoices = invoices;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, LocalDate dueDate) {
        var checks = new Checks();
        checks.required("version", version);
        DueDate.check(checks, "dueDate", dueDate);
        return change.apply(
                checks,
                () -> invoices.find(id),
                invoice -> invoice.changeDueDate(dueDate),
                invoice -> invoices.saveDraft(invoice, version));
    }
}
