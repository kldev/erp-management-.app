package erp.sales.application;

import erp.inventory.DocumentStock;
import erp.inventory.NotEnoughStockException;
import erp.inventory.NotEnoughStockException.Shortage;
import erp.sales.domain.Customer;
import erp.sales.domain.NewOrder;
import erp.sales.domain.Order;
import erp.sales.domain.OrderDraft;
import erp.sales.domain.OrderErrors;
import erp.sales.domain.OrderLine;
import erp.shared.application.RefusedException;
import erp.shared.application.Today;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.FieldError;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Money;
import erp.shared.domain.Result;
import erp.shared.domain.Uuid7;
import erp.tax.ExchangeRates;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;

/**
 * Saves the order and takes its goods from stock. A request repeated with the same key gives the
 * same order, whatever has happened to it since then.
 */
@Service
public class CreateOrder {

    public static final String KEY_FIELD = "Idempotency-Key";

    /** The same for the first request and for every repeated one. The version is always 1. */
    public record Created(UUID id, String number, Money netTotal) {}

    private final Orders orders;
    private final Customers customers;
    private final OrderProducts orderProducts;
    private final DocumentStock stock;
    private final Warehouse warehouse;
    private final ExchangeRates exchangeRates;
    private final Today today;
    private final WriteSession writeSession;

    CreateOrder(
            Orders orders,
            Customers customers,
            OrderProducts orderProducts,
            DocumentStock stock,
            Warehouse warehouse,
            ExchangeRates exchangeRates,
            Today today,
            WriteSession writeSession) {
        this.orders = orders;
        this.customers = customers;
        this.orderProducts = orderProducts;
        this.stock = stock;
        this.warehouse = warehouse;
        this.exchangeRates = exchangeRates;
        this.today = today;
        this.writeSession = writeSession;
    }

    public Result<Created> handle(UUID requestKey, OrderDraft.Input input) {
        var checks = new Checks();
        checks.required(KEY_FIELD, requestKey);
        var draft = OrderDraft.check(checks, input, warehouse.address());
        if (!checks.failed()) {
            // Before the customer, the products and the stock, which may have changed since.
            var first = orders.findByRequestKey(requestKey);
            if (first.isPresent()) {
                return repeated(first.get(), draft);
            }
        }
        var customer = findCustomer(checks, draft.customerId());
        customer.ifPresent(known -> draft.delivery().checkCustomer(checks, known.details().kind()));
        var products = orderProducts.find(checks, draft.lines());
        if (checks.failed()) {
            return checks.refused();
        }
        var rate = exchangeRates.forDocumentsOf(today.date(), draft.currency());
        // The customer or a product may change before the write. Nobody waits for that, because
        // the result is the same as if the order had been saved a moment earlier.
        return switch (NewOrder.create(
                Uuid7.create(), draft, customer.orElseThrow(), products, rate)) {
            case Result.Refused<NewOrder>(var refusal) -> Result.refused(refusal);
            case Result.Ok<NewOrder>(var order) -> save(order, requestKey, draft);
        };
    }

    private Optional<Customer> findCustomer(Checks checks, UUID id) {
        if (id == null) {
            return Optional.empty();
        }
        var customer = customers.find(id);
        if (customer.isEmpty()) {
            checks.add("customerId", GeneralErrors.UNKNOWN_REFERENCE);
        }
        return customer;
    }

    private Result<Created> save(NewOrder order, UUID requestKey, OrderDraft draft) {
        try {
            return Result.ok(
                    writeSession.execute(() -> {
                        var number = orders.create(order, requestKey);
                        stock.issue(
                                OrderStock.document(order.id(), number),
                                OrderStock.lines(order.lines()));
                        return new Created(order.id(), number, order.netTotal());
                    }));
        } catch (NotEnoughStockException e) {
            return Result.refused(e.refusal().withErrors(missingLines(e, draft)));
        } catch (RefusedException e) {
            // The same request came twice at once and the other one was first.
            if (e.refusal().equals(OrderErrors.KEY_ALREADY_USED)) {
                return repeated(orders.findByRequestKey(requestKey).orElseThrow(), draft);
            }
            throw e;
        }
    }

    /** In the order of the lines, which the caller knows by their position. */
    private static List<FieldError> missingLines(NotEnoughStockException e, OrderDraft draft) {
        var available =
                e.shortages().stream()
                        .collect(Collectors.toMap(Shortage::productId, Shortage::available));
        return IntStream.range(0, draft.lines().size())
                .filter(i -> available.containsKey(draft.lines().get(i).productId()))
                .mapToObj(i ->
                        new FieldError(
                                "lines[" + i + "].quantity",
                                e.refusal().code(),
                                available.get(draft.lines().get(i).productId())))
                .toList();
    }

    private static Result<Created> repeated(Order first, OrderDraft draft) {
        return first.isResultOf(draft)
                ? Result.ok(new Created(first.id(), first.number(), OrderLine.total(first.lines())))
                : Result.refused(OrderErrors.KEY_ALREADY_USED);
    }
}
