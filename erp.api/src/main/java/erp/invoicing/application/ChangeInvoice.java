package erp.invoicing.application;

import erp.invoicing.domain.InvoiceDraft;
import erp.shared.application.AggregateChange;
import erp.shared.application.Today;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import erp.shared.domain.TaxedSale;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Changes a draft without an order. */
@Service
public class ChangeInvoice {

    private final Invoices invoices;
    private final InvoiceCustomers customers;
    private final InvoiceTaxes taxes;
    private final Today today;
    private final AggregateChange change;

    ChangeInvoice(
            Invoices invoices,
            InvoiceCustomers customers,
            InvoiceTaxes taxes,
            Today today,
            AggregateChange change) {
        this.invoices = invoices;
        this.customers = customers;
        this.taxes = taxes;
        this.today = today;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, InvoiceDraft.Input input) {
        var checks = new Checks();
        checks.required("version", version);
        var draft = InvoiceDraft.check(checks, input);
        var customer = customers.find(checks, draft.customerId());
        return change.apply(
                checks,
                () -> invoices.find(id),
                invoice ->
                        invoice.change(
                                draft,
                                customer.orElseThrow().active(),
                                taxes.of(today.date(), TaxedSale.inPoland(), draft.items())),
                invoice -> invoices.saveDraft(invoice, version));
    }
}
