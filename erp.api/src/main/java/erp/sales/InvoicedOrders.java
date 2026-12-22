package erp.sales;

import erp.shared.domain.CountryCode;
import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Orders as invoices see them. */
public interface InvoicedOrders {

    /** The content never changes, only the version and whether the order is cancelled. */
    record InvoicedOrder(
            UUID id,
            UUID customerId,
            boolean cancelled,
            CountryCode deliveryCountry,
            List<Line> lines,
            long version) {}

    /** The discount is in percent. The net amount is already rounded. */
    record Line(
            String sku,
            String name,
            VatCategory vatCategory,
            int quantity,
            Money unitPrice,
            BigDecimal discount,
            Money net) {}

    Optional<InvoicedOrder> find(UUID id);

    /**
     * Needs an open write session. Gives the order a new version, so an order cancelled at the same
     * moment refuses the invoice, and the other way round.
     */
    void markInvoiced(UUID id, long expectedVersion);
}
