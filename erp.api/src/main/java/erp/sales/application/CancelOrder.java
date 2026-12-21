package erp.sales.application;

import erp.inventory.DocumentStock;
import erp.sales.domain.Order;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Cancels the order and gives its goods back to the stock, both or neither. */
@Service
public class CancelOrder {

    private final Orders orders;
    private final DocumentStock stock;
    private final AggregateChange change;

    CancelOrder(Orders orders, DocumentStock stock, AggregateChange change) {
        this.orders = orders;
        this.stock = stock;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> orders.find(id),
                Order::cancel,
                order -> {
                    // The version first: a refused one must not touch the stock.
                    var newVersion = orders.saveCancelled(order, version);
                    stock.takeBack(
                            OrderStock.document(order.id(), order.number()),
                            OrderStock.lines(order.lines()));
                    return newVersion;
                });
    }
}
