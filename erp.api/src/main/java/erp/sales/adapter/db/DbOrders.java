package erp.sales.adapter.db;

import erp.sales.application.Orders;
import erp.sales.domain.Delivery;
import erp.sales.domain.Discount;
import erp.sales.domain.NewOrder;
import erp.sales.domain.Order;
import erp.sales.domain.OrderLine;
import erp.sales.domain.OrderStatus;
import erp.shared.application.Actor;
import erp.shared.application.Chunk;
import erp.shared.domain.Address;
import erp.shared.domain.CountryCode;
import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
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
    public Optional<Order> find(UUID id) {
        return rows.findById(id).map(this::toDomain);
    }

    @Override
    public Optional<Shown> show(UUID id) {
        return rows.findById(id)
                .map(row ->
                        new Shown(
                                toDomain(row),
                                row.customerName,
                                new Money(row.netTotal, Currency.valueOf(row.currency)),
                                toRate(row),
                                row.createdAt,
                                row.createdByName,
                                row.shippedAt,
                                row.deliveredAt,
                                row.cancelledAt,
                                row.invoiceId == null
                                        ? null
                                        : new OrderInvoice(
                                                row.invoiceId,
                                                row.invoiceNumber,
                                                row.invoiceStatus)));
    }

    @Override
    @Transactional(readOnly = true)
    public Chunk<Summary> list(Filter filter, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        var slice = rows.findBy(OrderListView.matching(filter), query -> query.slice(pageable));
        return new Chunk<>(
                slice.getContent().stream().map(DbOrders::toSummary).toList(), slice.hasNext());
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
        var rate = Optional.ofNullable(order.exchangeRate());
        return db.sql(
                        "call app.order_create(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, null)")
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
                        rate.map(ExchangeRate::rate).orElse(null),
                        rate.map(ExchangeRate::table).orElse(null),
                        rate.map(ExchangeRate::publishedOn).orElse(null),
                        total.amount(),
                        toJson(order.lines()))
                .query(String.class)
                .single();
    }

    @Override
    public long saveShipped(Order order, long expectedVersion) {
        return newVersion("call app.order_ship(?, ?)", order.id(), expectedVersion);
    }

    @Override
    public long saveDelivered(Order order, long expectedVersion) {
        return newVersion("call app.order_deliver(?, ?)", order.id(), expectedVersion);
    }

    @Override
    public long saveCancelled(Order order, long expectedVersion) {
        return newVersion("call app.order_cancel(?, ?)", order.id(), expectedVersion);
    }

    /** Procedures take the expected version and give back the new one in the same parameter. */
    private long newVersion(String call, Object... parameters) {
        return db.sql(call).params(parameters).query(Long.class).single();
    }

    private static Summary toSummary(OrderListRow row) {
        return new Summary(
                row.id,
                row.number,
                row.createdAt,
                row.customerId,
                row.customerName,
                OrderStatus.of(row.status).orElseThrow(),
                new Money(row.netTotal, Currency.valueOf(row.currency)));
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

    private static ExchangeRate toRate(OrderListRow row) {
        return row.exchangeRate == null
                ? null
                : new ExchangeRate(
                        Currency.valueOf(row.currency),
                        row.exchangeRate,
                        row.exchangeRateTable,
                        row.exchangeRateDate);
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
                row.invoiceId != null,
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
