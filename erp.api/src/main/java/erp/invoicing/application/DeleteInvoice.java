package erp.invoicing.application;

import erp.invoicing.domain.Invoice;
import erp.shared.application.WriteSession;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Deletes a draft. Nothing is left to repeat it on, so the second time it is not found. */
@Service
public class DeleteInvoice {

    private final Invoices invoices;
    private final WriteSession writeSession;

    DeleteInvoice(Invoices invoices, WriteSession writeSession) {
        this.invoices = invoices;
        this.writeSession = writeSession;
    }

    /** Returns the identifier of the deleted invoice. */
    public Result<UUID> handle(UUID id, long version) {
        var found = invoices.find(id);
        if (found.isEmpty()) {
            return Result.refused(GeneralErrors.NOT_FOUND);
        }
        return switch (found.get().delete()) {
            case Result.Refused<Invoice>(var refusal) -> Result.refused(refusal);
            case Result.Ok<Invoice>(var invoice) ->
                    Result.ok(
                            writeSession.execute(() -> {
                                invoices.delete(invoice, version);
                                return invoice.id();
                            }));
        };
    }
}
