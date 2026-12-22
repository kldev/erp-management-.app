package erp.invoicing.application;

import erp.invoicing.domain.ExportEvidence;
import erp.shared.application.AggregateChange;
import erp.shared.application.Today;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import erp.shared.domain.Uuid7;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Evidence is never edited: a mistake is removed and added again, and the history has both. */
@Service
public class ChangeEvidence {

    private final Invoices invoices;
    private final Today today;
    private final AggregateChange change;

    ChangeEvidence(Invoices invoices, Today today, AggregateChange change) {
        this.invoices = invoices;
        this.today = today;
        this.change = change;
    }

    public Result<Long> add(UUID invoiceId, Long version, ExportEvidence.Input input) {
        var checks = new Checks();
        checks.required("version", version);
        var evidence = ExportEvidence.check(checks, Uuid7.create(), input, today.date());
        return change.apply(
                checks,
                () -> invoices.findWithEvidence(invoiceId),
                invoice -> invoice.add(evidence),
                _ -> invoices.addEvidence(invoiceId, evidence, version));
    }

    public Result<Long> remove(UUID invoiceId, UUID evidenceId, Long version) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> invoices.findWithEvidence(invoiceId),
                invoice -> invoice.remove(evidenceId),
                _ -> invoices.removeEvidence(invoiceId, evidenceId, version));
    }
}
