package erp.sales.domain;

import erp.shared.domain.Money;
import erp.shared.domain.Result;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** An order to be saved. The database gives it a number. */
public record NewOrder(UUID id, UUID customerId, Delivery delivery, List<OrderLine> lines) {

    public NewOrder {
        lines = List.copyOf(lines);
    }

    /**
     * The customer and all the products of the draft are known. Only the database knows the stock.
     */
    public static Result<NewOrder> create(
            UUID id, OrderDraft draft, Customer customer, Map<UUID, SoldProduct> products) {
        if (!customer.active()) {
            return Result.refused(OrderErrors.CUSTOMER_INACTIVE);
        }
        if (draft.lines().stream().anyMatch(line -> !products.get(line.productId()).active())) {
            return Result.refused(OrderErrors.PRODUCT_INACTIVE);
        }
        var lines =
                draft.lines().stream()
                        .map(line ->
                                OrderLine.of(
                                        products.get(line.productId()),
                                        line.quantity(),
                                        line.discount()))
                        .toList();
        return Result.ok(new NewOrder(id, customer.id(), draft.delivery(), lines));
    }

    public Money netTotal() {
        return OrderLine.total(lines);
    }
}
