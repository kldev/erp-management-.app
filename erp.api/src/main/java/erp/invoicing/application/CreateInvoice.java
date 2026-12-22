package erp.invoicing.application;

import erp.invoicing.domain.Invoice;
import erp.invoicing.domain.InvoiceDraft;
import erp.shared.application.Today;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import erp.shared.domain.TaxedSale;
import erp.shared.domain.Uuid7;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Makes a draft without an order. A request repeated by mistake makes one that can be deleted. */
@Service
public class CreateInvoice {

    private final Invoices invoices;
    private final InvoiceCustomers customers;
    private final InvoiceTaxes taxes;
    private final Today today;
    private final WriteSession writeSession;

    CreateInvoice(
            Invoices invoices,
            InvoiceCustomers customers,
            InvoiceTaxes taxes,
            Today today,
            WriteSession writeSession) {
        this.invoices = invoices;
        this.customers = customers;
        this.taxes = taxes;
        this.today = today;
        this.writeSession = writeSession;
    }

    public Result<UUID> handle(InvoiceDraft.Input input) {
        var checks = new Checks();
        var draft = InvoiceDraft.check(checks, input);
        var customer = customers.find(checks, draft.customerId());
        if (checks.failed()) {
            return checks.refused();
        }
        var decided =
                Invoice.withoutOrder(
                        Uuid7.create(),
                        draft,
                        customer.orElseThrow().active(),
                        taxes.of(today.date(), TaxedSale.inPoland(), draft.items()));
        return switch (decided) {
            case Result.Refused<Invoice>(var refusal) -> Result.refused(refusal);
            case Result.Ok<Invoice>(var invoice) -> {
                writeSession.execute(() -> {
                    invoices.create(invoice);
                    return invoice.id();
                });
                yield Result.ok(invoice.id());
            }
        };
    }
}
