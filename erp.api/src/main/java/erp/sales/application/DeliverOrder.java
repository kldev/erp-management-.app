package erp.sales.application;

import erp.sales.domain.Order;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class DeliverOrder {

    private final Orders orders;
    private final AggregateChange change;

    DeliverOrder(Orders orders, AggregateChange change) {
        this.orders = orders;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> orders.find(id),
                Order::deliver,
                order -> orders.saveDelivered(order, version));
    }
}
