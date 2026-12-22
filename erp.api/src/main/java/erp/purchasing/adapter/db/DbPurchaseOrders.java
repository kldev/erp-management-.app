package erp.purchasing.adapter.db;

import erp.purchasing.application.PurchaseOrders;
import erp.purchasing.domain.PurchaseOrder;
import erp.purchasing.domain.PurchaseOrderLine;
import erp.purchasing.domain.PurchaseOrderStatus;
import erp.shared.application.Actor;
import erp.shared.application.Chunk;
import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/** Reads purchases from views and changes them only through procedures. */
@Repository
class DbPurchaseOrders implements PurchaseOrders {

    /** The procedure expects names of columns. */
    private static final JsonMapper LINES =
            JsonMapper.builder()
                    .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                    .build();

    /** A line as the procedure reads it. The currency is the one of the purchase. */
    private record SavedLine(
            UUID productId,
            String sku,
            String productName,
            String vatCategory,
            int quantity,
            BigDecimal unitCost,
            BigDecimal net) {}

    private final PurchaseOrderListView rows;
    private final PurchaseOrderLineView lines;
    private final JdbcClient db;

    DbPurchaseOrders(
            PurchaseOrderListView rows,
            PurchaseOrderLineView lines,
            @Qualifier("writeJdbc") JdbcClient db) {
        this.rows = rows;
        this.lines = lines;
        this.db = db;
    }

    /** In one snapshot, like {@link #show}. */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<PurchaseOrder> find(UUID id) {
        return show(id).map(Shown::purchase);
    }

    /**
     * Lines of a draft may change, and they are read separately. One snapshot for both queries
     * keeps them together with their purchase.
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<Shown> show(UUID id) {
        return rows.findById(id)
                .map(row -> {
                    var currency = Currency.valueOf(row.currency);
                    var shown =
                            lines.findByPurchaseOrderIdOrderByPosition(id).stream()
                                    .map(line ->
                                            new ShownLine(
                                                    toDomain(line, currency), line.productActive))
                                    .toList();
                    return new Shown(
                            toDomain(row, shown.stream().map(ShownLine::line).toList()),
                            shown,
                            row.supplierName,
                            row.authorName,
                            row.createdAt,
                            row.submittedAt,
                            toMove(row.approvedByName, row.approvedAt),
                            toMove(row.receivedByName, row.receivedAt),
                            row.cancelledAt);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Chunk<Summary> list(Filter filter, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        var slice =
                rows.findBy(PurchaseOrderListView.matching(filter), query -> query.slice(pageable));
        return new Chunk<>(
                slice.getContent().stream().map(DbPurchaseOrders::toSummary).toList(),
                slice.hasNext());
    }

    @Override
    public Optional<FirstRequest> findByRequestKey(UUID requestKey) {
        return rows.findByCreatedByAndRequestKey(Actor.current().id(), requestKey)
                .map(row -> new FirstRequest(row.id, row.number, row.requestDigest));
    }

    @Override
    public String create(PurchaseOrder purchase, UUID requestKey, String requestDigest) {
        var total = purchase.netTotal();
        return db.sql("call app.purchase_order_create(?, ?, ?, ?, ?, ?, ?::jsonb, null)")
                .params(
                        purchase.id(),
                        requestKey,
                        requestDigest,
                        purchase.supplierId(),
                        total.currency().name(),
                        total.amount(),
                        toJson(purchase.lines()))
                .query(String.class)
                .single();
    }

    @Override
    public long saveContent(PurchaseOrder purchase, long expectedVersion) {
        return newVersion(
                "call app.purchase_order_change(?, ?, ?, ?, ?::jsonb, ?)",
                purchase.id(),
                purchase.supplierId(),
                purchase.currency().name(),
                purchase.netTotal().amount(),
                toJson(purchase.lines()),
                expectedVersion);
    }

    @Override
    public long saveSubmitted(PurchaseOrder purchase, long expectedVersion) {
        var rate = Optional.ofNullable(purchase.exchangeRate());
        return newVersion(
                "call app.purchase_order_submit(?, ?, ?, ?, ?)",
                purchase.id(),
                rate.map(ExchangeRate::rate).orElse(null),
                rate.map(ExchangeRate::table).orElse(null),
                rate.map(ExchangeRate::publishedOn).orElse(null),
                expectedVersion);
    }

    @Override
    public long saveApproved(PurchaseOrder purchase, long expectedVersion) {
        return newVersion("call app.purchase_order_approve(?, ?)", purchase.id(), expectedVersion);
    }

    @Override
    public long saveReceived(PurchaseOrder purchase, long expectedVersion) {
        return newVersion("call app.purchase_order_receive(?, ?)", purchase.id(), expectedVersion);
    }

    @Override
    public long saveCancelled(PurchaseOrder purchase, long expectedVersion) {
        return newVersion("call app.purchase_order_cancel(?, ?)", purchase.id(), expectedVersion);
    }

    @Override
    public void delete(PurchaseOrder purchase, long expectedVersion) {
        db.sql("call app.purchase_order_delete(?, ?)")
                .params(purchase.id(), expectedVersion)
                .update();
    }

    /** Procedures take the expected version and give back the new one in the same parameter. */
    private long newVersion(String call, Object... parameters) {
        return db.sql(call).params(parameters).query(Long.class).single();
    }

    private static Move toMove(String personName, Instant at) {
        return at == null ? null : new Move(personName, at);
    }

    private static Summary toSummary(PurchaseOrderListRow row) {
        return new Summary(
                row.id,
                row.number,
                row.createdAt,
                row.supplierId,
                row.supplierName,
                PurchaseOrderStatus.of(row.status).orElseThrow(),
                new Money(row.netTotal, Currency.valueOf(row.currency)));
    }

    private static String toJson(List<PurchaseOrderLine> lines) {
        return LINES.writeValueAsString(
                lines.stream()
                        .map(line ->
                                new SavedLine(
                                        line.productId(),
                                        line.sku(),
                                        line.productName(),
                                        line.vatCategory().code(),
                                        line.quantity(),
                                        line.unitCost().amount(),
                                        line.net().amount()))
                        .toList());
    }

    private static PurchaseOrder toDomain(PurchaseOrderListRow row, List<PurchaseOrderLine> lines) {
        return new PurchaseOrder(
                row.id,
                row.number,
                row.supplierId,
                PurchaseOrderStatus.of(row.status).orElseThrow(),
                row.authorId,
                toRate(row),
                lines,
                row.version);
    }

    private static ExchangeRate toRate(PurchaseOrderListRow row) {
        return row.exchangeRate == null
                ? null
                : new ExchangeRate(
                        Currency.valueOf(row.currency),
                        row.exchangeRate,
                        row.exchangeRateTable,
                        row.exchangeRateDate);
    }

    private static PurchaseOrderLine toDomain(PurchaseOrderLineRow row, Currency currency) {
        return new PurchaseOrderLine(
                row.productId,
                row.sku,
                row.productName,
                VatCategory.of(row.vatCategory).orElseThrow(),
                row.quantity,
                new Money(row.unitCost, currency),
                new Money(row.net, currency));
    }
}
