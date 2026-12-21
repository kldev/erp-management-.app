package erp.sales.domain;

import erp.shared.domain.Address;
import erp.shared.domain.Checks;
import java.util.List;
import java.util.UUID;

/** Checked data of a new order, before anybody looked whether the customer and products exist. */
public record OrderDraft(UUID customerId, Delivery delivery, List<OrderLineDraft> lines) {

    /** As it came in a request. */
    public record Input(
            UUID customerId,
            Boolean pickup,
            Address.Input deliveryAddress,
            List<OrderLineDraft.Input> lines) {}

    public OrderDraft {
        lines = List.copyOf(lines);
    }

    /** The result is valid only when no check failed. */
    public static OrderDraft check(Checks checks, Input input, Address warehouse) {
        checks.required("customerId", input.customerId());
        return new OrderDraft(
                input.customerId(),
                Delivery.check(checks, input.pickup(), input.deliveryAddress(), warehouse),
                OrderLineDraft.check(checks, input.lines()));
    }
}
