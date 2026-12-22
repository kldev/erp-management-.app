package erp.sales.domain;

import erp.shared.domain.Refusal;
import erp.shared.domain.Result;
import erp.shared.domain.Versioned;
import java.util.List;
import java.util.UUID;

/**
 * A saved order. Only its status changes, a mistake is fixed by cancelling it. It is invoiced when
 * it has an invoice that is not cancelled, also a draft.
 */
public record Order(
        UUID id,
        String number,
        UUID customerId,
        OrderStatus status,
        Delivery delivery,
        List<OrderLine> lines,
        boolean invoiced,
        long version)
        implements Versioned {

    public Order {
        lines = List.copyOf(lines);
    }

    public Result<Order> ship() {
        return move(OrderStatus.PENDING, OrderStatus.SHIPPED, OrderErrors.NOT_PENDING);
    }

    public Result<Order> deliver() {
        return move(OrderStatus.SHIPPED, OrderStatus.DELIVERED, OrderErrors.NOT_SHIPPED);
    }

    /** The invoice has to go first, so nobody is asked to pay for a cancelled order. */
    public Result<Order> cancel() {
        if (status == OrderStatus.PENDING && invoiced) {
            return Result.refused(OrderErrors.HAS_ACTIVE_INVOICE);
        }
        return move(OrderStatus.PENDING, OrderStatus.CANCELLED, OrderErrors.NOT_PENDING);
    }

    /**
     * Whether the same request would ask for this order. Prices and the exchange rate do not count,
     * because they are not in a request, and neither does the address of a pickup.
     */
    public boolean isResultOf(OrderDraft draft) {
        var asked =
                lines.stream()
                        .map(line ->
                                new OrderLineDraft(
                                        line.productId(), line.quantity(), line.discount()))
                        .toList();
        var sameDelivery =
                delivery.pickup() ? draft.delivery().pickup() : delivery.equals(draft.delivery());
        return customerId.equals(draft.customerId())
                && OrderLine.total(lines).currency() == draft.currency()
                && sameDelivery
                && asked.equals(draft.lines());
    }

    /** An order already in the requested status stays as it is, and that is a success. */
    private Result<Order> move(OrderStatus from, OrderStatus to, Refusal otherwise) {
        if (status == to) {
            return Result.ok(this);
        }
        return status == from
                ? Result.ok(
                        new Order(id, number, customerId, to, delivery, lines, invoiced, version))
                : Result.refused(otherwise);
    }
}
