package erp.invoicing.adapter.db;

import erp.invoicing.application.Invoices;
import erp.invoicing.domain.Invoice;
import erp.invoicing.domain.InvoiceLine;
import erp.invoicing.domain.InvoiceStatus;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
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
            BigDecimal gross) {}

    private final InvoiceListView rows;
    private final JdbcClient db;

    DbInvoices(InvoiceListView rows, @Qualifier("writeJdbc") JdbcClient db) {
        this.rows = rows;
        this.db = db;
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
                line.gross().amount());
    }
}
