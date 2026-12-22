package erp.sales.domain;

import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Money;
import erp.shared.domain.Result;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** An order to be saved. The database gives it a number. In PLN the exchange rate is null. */
public record NewOrder(
        UUID id,
        UUID customerId,
        Delivery delivery,
        ExchangeRate exchangeRate,
        List<OrderLine> lines) {

    public NewOrder {
        lines = List.copyOf(lines);
    }

    /**
     * The customer and all the products of the draft are known. Only the database knows the stock.
     * The rate is the one for documents of today, if there is any.
     */
    public static Result<NewOrder> create(
            UUID id,
            OrderDraft draft,
            Customer customer,
            Map<UUID, SoldProduct> products,
            Optional<ExchangeRate> rate) {
        if (!customer.active()) {
            return Result.refused(OrderErrors.CUSTOMER_INACTIVE);
        }
        if (draft.lines().stream().anyMatch(line -> !products.get(line.productId()).active())) {
            return Result.refused(OrderErrors.PRODUCT_INACTIVE);
        }
        // Last, because nobody can do anything about it but wait.
        if (draft.currency() != Currency.PLN && rate.isEmpty()) {
            return Result.refused(GeneralErrors.EXCHANGE_RATE_MISSING);
        }
        var lines =
                draft.lines().stream()
                        .map(line ->
                                OrderLine.of(
                                        products.get(line.productId()).pricedAt(rate),
                                        line.quantity(),
                                        line.discount()))
                        .toList();
        return Result.ok(
                new NewOrder(id, customer.id(), draft.delivery(), rate.orElse(null), lines));
    }

    public Money netTotal() {
        return OrderLine.total(lines);
    }
}
