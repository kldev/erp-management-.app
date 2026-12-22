package erp.invoicing.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.Currency;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Checked data of an invoice without an order, before anybody looked whether the customer exists.
 */
public record InvoiceDraft(UUID customerId, LocalDate dueDate, List<InvoiceItem> items) {

    /** As it came in a request. */
    public record Input(
            UUID customerId, String currency, LocalDate dueDate, List<InvoiceItem.Input> lines) {}

    public InvoiceDraft {
        items = List.copyOf(items);
    }

    /** The result is valid only when no check failed. */
    public static InvoiceDraft check(Checks checks, Input input) {
        checks.required("customerId", input.customerId());
        var currency = Currency.check(checks, "currency", input.currency());
        return new InvoiceDraft(
                input.customerId(),
                DueDate.check(checks, "dueDate", input.dueDate()),
                InvoiceItem.check(checks, currency, input.lines()));
    }
}
