package erp.invoicing.adapter.db;

import erp.invoicing.application.Invoices;
import erp.invoicing.domain.Buyer;
import erp.invoicing.domain.EvidenceKind;
import erp.invoicing.domain.ExportEvidence;
import erp.invoicing.domain.Invoice;
import erp.invoicing.domain.InvoiceEvidence;
import erp.invoicing.domain.InvoiceItem;
import erp.invoicing.domain.InvoiceLine;
import erp.invoicing.domain.InvoiceStatus;
import erp.shared.application.Chunk;
import erp.shared.domain.Address;
import erp.shared.domain.CountryCode;
import erp.shared.domain.Currency;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.ExchangeRate;
import erp.shared.domain.Money;
import erp.shared.domain.TaxBasis;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.TaxNumber;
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
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/** Reads invoices from views and changes them only through procedures. */
@Repository
class DbInvoices implements Invoices {

    /** The procedure expects names of columns. */
    private static final JsonMapper LINES =
            JsonMapper.builder()
                    .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                    .build();

    /** A line as the procedure reads it. The currency is the one of the invoice. */
    private record SavedLine(
            String sku,
            String name,
            String vatCategory,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal discount,
            BigDecimal net,
            BigDecimal vatRate,
            String vatCountry,
            String taxBasis,
            BigDecimal vat,
            BigDecimal gross,
            BigDecimal vatPln) {}

    private final InvoiceListView rows;
    private final InvoiceLineView lines;
    private final ExportEvidenceView evidence;
    private final JdbcClient db;

    DbInvoices(
            InvoiceListView rows,
            InvoiceLineView lines,
            ExportEvidenceView evidence,
            @Qualifier("writeJdbc") JdbcClient db) {
        this.rows = rows;
        this.lines = lines;
        this.evidence = evidence;
        this.db = db;
    }

    /**
     * Lines of a draft may change, and they are read separately. One snapshot for both queries
     * keeps them together with their invoice.
     */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<Invoice> find(UUID id) {
        return rows.findById(id).map(this::toDomain);
    }

    /** In one snapshot, like {@link #find}. */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<InvoiceEvidence> findWithEvidence(UUID id) {
        return rows.findById(id)
                .map(row ->
                        new InvoiceEvidence(
                                toDomain(row),
                                evidence.findByInvoiceIdOrderByAddedAtAscIdAsc(id).stream()
                                        .map(DbInvoices::toDomain)
                                        .toList()));
    }

    /** In one snapshot, like {@link #find}. */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<Shown> show(UUID id) {
        return rows.findById(id)
                .map(row ->
                        new Shown(
                                toDomain(row),
                                row.orderNumber,
                                toBuyer(row),
                                row.overdue,
                                row.createdAt,
                                row.createdByName,
                                row.paidAt,
                                row.cancelledAt,
                                evidence.findByInvoiceIdOrderByAddedAtAscIdAsc(id).stream()
                                        .map(DbInvoices::toShown)
                                        .toList()));
    }

    @Override
    @Transactional(readOnly = true)
    public Chunk<Summary> list(Filter filter, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        var slice = rows.findBy(InvoiceListView.matching(filter), query -> query.slice(pageable));
        return new Chunk<>(
                slice.getContent().stream().map(DbInvoices::toSummary).toList(), slice.hasNext());
    }

    @Override
    public List<DraftAbroad> draftsAbroad() {
        return rows.findDraftsAbroad().stream()
                .map(row -> new DraftAbroad(new CountryCode(row.deliveryCountry), toBuyer(row)))
                .toList();
    }

    @Override
    public boolean hasActiveFor(UUID orderId) {
        return rows.existsByOrderIdAndStatusNot(orderId, InvoiceStatus.CANCELLED.code());
    }

    @Override
    public void create(Invoice invoice) {
        var totals = invoice.totals();
        db.sql("call app.invoice_create(?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb)")
                .params(
                        invoice.id(),
                        invoice.orderId(),
                        invoice.customerId(),
                        invoice.deliveryCountry().value(),
                        invoice.dueDate(),
                        totals.net().currency().name(),
                        totals.net().amount(),
                        totals.vat().amount(),
                        totals.gross().amount(),
                        toJson(invoice.lines()))
                .update();
    }

    @Override
    public long saveDraft(Invoice invoice, long expectedVersion) {
        var totals = invoice.totals();
        return newVersion(
                "call app.invoice_change(?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?)",
                invoice.id(),
                invoice.customerId(),
                invoice.dueDate(),
                totals.net().currency().name(),
                totals.net().amount(),
                totals.vat().amount(),
                totals.gross().amount(),
                toJson(invoice.lines()),
                expectedVersion);
    }

    @Override
    public Numbered saveSent(Invoice invoice, long expectedVersion) {
        var buyer = invoice.buyer();
        var taxNumber = buyer.taxNumber();
        var address = buyer.address();
        var rate = Optional.ofNullable(invoice.exchangeRate());
        var totals = invoice.totals();
        return db.sql(
                        """
                        call app.invoice_send(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?, null)
                        """)
                .params(
                        invoice.id(),
                        invoice.issueDate(),
                        buyer.kind().code(),
                        buyer.name(),
                        taxNumber == null ? null : taxNumber.country().value(),
                        taxNumber == null ? null : taxNumber.number(),
                        address.street(),
                        address.postalCode(),
                        address.city(),
                        address.country().value(),
                        rate.map(ExchangeRate::rate).orElse(null),
                        rate.map(ExchangeRate::table).orElse(null),
                        rate.map(ExchangeRate::publishedOn).orElse(null),
                        totals.net().amount(),
                        totals.vat().amount(),
                        totals.gross().amount(),
                        toJson(invoice.lines()),
                        expectedVersion)
                .query((row, _) ->
                        new Numbered(row.getString("p_number"), row.getLong("p_version")))
                .single();
    }

    @Override
    public long savePaid(Invoice invoice, long expectedVersion) {
        return newVersion("call app.invoice_pay(?, ?)", invoice.id(), expectedVersion);
    }

    @Override
    public long saveCancelled(Invoice invoice, long expectedVersion) {
        return newVersion("call app.invoice_cancel(?, ?)", invoice.id(), expectedVersion);
    }

    @Override
    public long addEvidence(UUID invoiceId, ExportEvidence added, long expectedVersion) {
        return newVersion(
                "call app.export_evidence_add(?, ?, ?, ?, ?, ?)",
                added.id(),
                invoiceId,
                added.kind().code(),
                added.documentNumber(),
                added.documentDate(),
                expectedVersion);
    }

    @Override
    public long removeEvidence(UUID invoiceId, UUID evidenceId, long expectedVersion) {
        return newVersion(
                "call app.export_evidence_remove(?, ?, ?)", evidenceId, invoiceId, expectedVersion);
    }

    @Override
    public void delete(Invoice invoice, long expectedVersion) {
        db.sql("call app.invoice_delete(?, ?)").params(invoice.id(), expectedVersion).update();
    }

    /** Procedures take the expected version and give back the new one in the same parameter. */
    private long newVersion(String call, Object... parameters) {
        return db.sql(call).params(parameters).query(Long.class).single();
    }

    private static ShownEvidence toShown(ExportEvidenceRow row) {
        return new ShownEvidence(toDomain(row), row.addedAt, row.addedByName);
    }

    private static ExportEvidence toDomain(ExportEvidenceRow row) {
        return new ExportEvidence(
                row.id,
                EvidenceKind.of(row.kind).orElseThrow(),
                row.documentNumber,
                row.documentDate);
    }

    private static Summary toSummary(InvoiceListRow row) {
        return new Summary(
                row.id,
                row.number,
                row.orderId,
                row.orderNumber,
                row.customerId,
                row.buyerName,
                InvoiceStatus.of(row.status).orElseThrow(),
                row.overdue,
                row.issueDate,
                row.dueDate,
                new Money(row.grossTotal, Currency.valueOf(row.currency)));
    }

    /** Without a number the view gives the current customer, who is not a part of the invoice. */
    private Invoice toDomain(InvoiceListRow row) {
        var currency = Currency.valueOf(row.currency);
        return new Invoice(
                row.id,
                row.number,
                row.orderId,
                row.customerId,
                InvoiceStatus.of(row.status).orElseThrow(),
                new CountryCode(row.deliveryCountry),
                row.issueDate,
                row.dueDate,
                row.number == null ? null : toBuyer(row),
                toRate(row, currency),
                lines.findByInvoiceIdOrderByPosition(row.id).stream()
                        .map(line -> toDomain(line, currency))
                        .toList(),
                row.version);
    }

    private static ExchangeRate toRate(InvoiceListRow row, Currency currency) {
        return row.exchangeRate == null
                ? null
                : new ExchangeRate(
                        currency, row.exchangeRate, row.exchangeRateTable, row.exchangeRateDate);
    }

    private static Buyer toBuyer(InvoiceListRow row) {
        return new Buyer(
                CustomerKind.of(row.buyerKind).orElseThrow(),
                row.buyerName,
                row.buyerTaxNumber == null
                        ? null
                        : new TaxNumber(new CountryCode(row.buyerTaxCountry), row.buyerTaxNumber),
                new Address(
                        row.buyerStreet,
                        row.buyerPostalCode,
                        row.buyerCity,
                        new CountryCode(row.buyerCountry)));
    }

    private static InvoiceLine toDomain(InvoiceLineRow row, Currency currency) {
        var item =
                new InvoiceItem(
                        row.sku,
                        row.name,
                        VatCategory.of(row.vatCategory).orElseThrow(),
                        row.quantity,
                        new Money(row.unitPrice, currency),
                        row.discount,
                        new Money(row.net, currency));
        return new InvoiceLine(
                item,
                new TaxDecision(
                        row.vatRate,
                        new CountryCode(row.vatCountry),
                        TaxBasis.of(row.taxBasis).orElseThrow()),
                new Money(row.vat, currency),
                new Money(row.gross, currency),
                row.vatPln == null ? null : new Money(row.vatPln, Currency.PLN));
    }

    private static String toJson(List<InvoiceLine> lines) {
        return LINES.writeValueAsString(lines.stream().map(DbInvoices::toSaved).toList());
    }

    private static SavedLine toSaved(InvoiceLine line) {
        var item = line.item();
        return new SavedLine(
                item.sku(),
                item.name(),
                item.vatCategory().code(),
                item.quantity(),
                item.unitPrice().amount(),
                item.discount(),
                item.net().amount(),
                line.tax().rate(),
                line.tax().country().value(),
                line.tax().basis().code(),
                line.vat().amount(),
                line.gross().amount(),
                line.vatInPln() == null ? null : line.vatInPln().amount());
    }
}
