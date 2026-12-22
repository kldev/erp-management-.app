package erp.invoicing.domain;

import erp.shared.domain.CountryCode;
import java.util.List;
import java.util.UUID;

/** What an invoice takes from an order. The content of an order never changes. */
public record OrderToInvoice(
        UUID id,
        UUID customerId,
        boolean cancelled,
        CountryCode deliveryCountry,
        List<InvoiceItem> items) {

    public OrderToInvoice {
        items = List.copyOf(items);
    }
}
