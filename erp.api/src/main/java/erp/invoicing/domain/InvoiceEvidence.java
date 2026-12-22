package erp.invoicing.domain;

import erp.shared.domain.Result;
import erp.shared.domain.Versioned;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** An invoice with its evidence. They share the version, so they never change at the same time. */
public record InvoiceEvidence(Invoice invoice, List<ExportEvidence> evidence) implements Versioned {

    public InvoiceEvidence {
        evidence = List.copyOf(evidence);
    }

    @Override
    public long version() {
        return invoice.version();
    }

    /** The same document added again changes nothing. */
    public Result<InvoiceEvidence> add(ExportEvidence added) {
        if (evidence.stream().anyMatch(added::isSameDocument)) {
            return Result.ok(this);
        }
        return change(Stream.concat(evidence.stream(), Stream.of(added)).toList());
    }

    /** What is not there has been removed already. */
    public Result<InvoiceEvidence> remove(UUID id) {
        var rest = evidence.stream().filter(kept -> !kept.id().equals(id)).toList();
        return rest.size() == evidence.size() ? Result.ok(this) : change(rest);
    }

    private Result<InvoiceEvidence> change(List<ExportEvidence> changed) {
        return invoice.needsEvidence()
                ? Result.ok(new InvoiceEvidence(invoice, changed))
                : Result.refused(InvoiceErrors.EVIDENCE_NOT_NEEDED);
    }
}
