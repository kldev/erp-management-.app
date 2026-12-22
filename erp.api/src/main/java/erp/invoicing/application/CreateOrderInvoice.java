package erp.invoicing.application;

import erp.invoicing.domain.DueDate;
import erp.invoicing.domain.Invoice;
import erp.invoicing.domain.InvoiceItem;
import erp.invoicing.domain.OrderToInvoice;
import erp.sales.Buyers;
import erp.sales.InvoicedOrders;
import erp.sales.InvoicedOrders.InvoicedOrder;
import erp.shared.application.Today;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import erp.shared.domain.Uuid7;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Makes a draft with all lines of an order. */
@Service
public class CreateOrderInvoice {

    private final InvoicedOrders orders;
    private final Buyers buyers;
    private final Invoices invoices;
    private final InvoiceTaxes taxes;
    private final Today today;
    private final WriteSession writeSession;

    CreateOrderInvoice(
            InvoicedOrders orders,
            Buyers buyers,
            Invoices invoices,
            InvoiceTaxes taxes,
            Today today,
            WriteSession writeSession) {
        this.orders = orders;
        this.buyers = buyers;
        this.invoices = invoices;
        this.taxes = taxes;
        this.today = today;
        this.writeSession = writeSession;
    }

    public Result<UUID> handle(UUID orderId, LocalDate dueDate) {
        var checks = new Checks();
        checks.required("orderId", orderId);
        DueDate.check(checks, "dueDate", dueDate);
        var found = findOrder(checks, orderId);
        if (checks.failed()) {
            return checks.refused();
        }
        var order = found.orElseThrow();
        var toInvoice = toDomain(order);
        var day = today.date();
        var buyer = InvoiceTaxes.toBuyer(buyers.find(order.customerId()).orElseThrow());
        var sale = taxes.saleTo(order.deliveryCountry(), buyer, day);
        var decided =
                Invoice.fromOrder(
                        Uuid7.create(),
                        toInvoice,
                        invoices.hasActiveFor(orderId),
                        dueDate,
                        sale,
                        taxes.of(day, sale, toInvoice.items()));
        return switch (decided) {
            case Result.Refused<Invoice>(var refusal) -> Result.refused(refusal);
            case Result.Ok<Invoice>(var invoice) -> {
                writeSession.execute(() -> {
                    // The invoice first: when two are created at once, the second one learns that
                    // the order has an invoice, and not only that something has changed.
                    invoices.create(invoice);
                    orders.markInvoiced(orderId, order.version());
                    return invoice.id();
                });
                yield Result.ok(invoice.id());
            }
        };
    }

    private Optional<InvoicedOrder> findOrder(Checks checks, UUID id) {
        if (id == null) {
            return Optional.empty();
        }
        var order = orders.find(id);
        if (order.isEmpty()) {
            checks.add("orderId", GeneralErrors.UNKNOWN_REFERENCE);
        }
        return order;
    }

    private static OrderToInvoice toDomain(InvoicedOrder order) {
        var items =
                order.lines().stream()
                        .map(line ->
                                new InvoiceItem(
                                        line.sku(),
                                        line.name(),
                                        line.vatCategory(),
                                        line.quantity(),
                                        line.unitPrice(),
                                        line.discount(),
                                        line.net()))
                        .toList();
        return new OrderToInvoice(
                order.id(), order.customerId(), order.cancelled(), order.deliveryCountry(), items);
    }
}
