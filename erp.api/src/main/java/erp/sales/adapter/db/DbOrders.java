package erp.sales.adapter.db;

import erp.sales.application.Orders;
import erp.sales.domain.Delivery;
import erp.sales.domain.Discount;
import erp.sales.domain.NewOrder;
import erp.sales.domain.Order;
import erp.sales.domain.OrderLine;
import erp.sales.domain.OrderStatus;
import erp.shared.application.Actor;
import erp.shared.domain.Address;
import erp.shared.domain.CountryCode;
import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/** Reads orders from views and changes them only through procedures. */
@Repository
class DbOrders implements Orders {

    /** The procedure expects names of columns. */
    private static final JsonMapper LINES =
            JsonMapper.builder()
                    .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                    .build();

    /** A line as the procedure reads it. The currency is the one of the order. */
    private record SavedLine(
            UUID productId,
            String sku,
            String productName,
            String vatCategory,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal discount,
            BigDecimal net) {}

    private final OrderListView rows;
    private final OrderLineView lines;
    private final JdbcClient db;

    DbOrders(OrderListView rows, OrderLineView lines, @Qualifier("writeJdbc") JdbcClient db) {
        this.rows = rows;
        this.lines = lines;
        this.db = db;
    }

    @Override
    public Optional<Order> findByRequestKey(UUID requestKey) {
        return rows.findByCreatedByAndRequestKey(Actor.current().id(), requestKey)
                .map(this::toDomain);
    }

    @Override
    public String create(NewOrder order, UUID requestKey) {
        var address = order.delivery().address();
        var total = order.netTotal();
        return db.sql("call app.order_create(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, null)")
                .params(
                        order.id(),
                        requestKey,
                        order.customerId(),
                        order.delivery().pickup(),
                        address.street(),
                        address.postalCode(),
                        address.city(),
                        address.country().value(),
                        total.currency().name(),
                        total.amount(),
                        toJson(order.lines()))
                .query(String.class)
                .single();
    }

    private static String toJson(List<OrderLine> lines) {
        return LINES.writeValueAsString(
                lines.stream()
                        .map(line ->
                                new SavedLine(
                                        line.productId(),
                                        line.sku(),
                                        line.productName(),
                                        line.vatCategory().code(),
                                        line.quantity(),
                                        line.unitPrice().amount(),
                                        line.discount().percent(),
                                        line.net().amount()))
                        .toList());
    }

    /** The lines never change, so reading them separately cannot mix two states. */
    private Order toDomain(OrderListRow row) {
        var currency = Currency.valueOf(row.currency);
        var address =
                new Address(row.street, row.postalCode, row.city, new CountryCode(row.country));
        return new Order(
                row.id,
                row.number,
                row.customerId,
                OrderStatus.of(row.status).orElseThrow(),
                new Delivery(row.pickup, address),
                lines.findByOrderIdOrderByPosition(row.id).stream()
                        .map(line -> toDomain(line, currency))
                        .toList(),
                row.version);
    }

    private static OrderLine toDomain(OrderLineRow row, Currency currency) {
        return new OrderLine(
                row.productId,
                row.sku,
                row.productName,
                VatCategory.of(row.vatCategory).orElseThrow(),
                row.quantity,
                new Money(row.unitPrice, currency),
                new Discount(row.discount),
                new Money(row.net, currency));
    }
}
