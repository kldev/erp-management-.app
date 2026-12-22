package erp.invoicing.adapter.db;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** A row of the view app.invoice_line_list. Read only. */
@Entity
@Immutable
@Table(schema = "app", name = "invoice_line_list")
@IdClass(InvoiceLineRow.Key.class)
class InvoiceLineRow {

    record Key(UUID invoiceId, int position) {}

    @Id UUID invoiceId;
    @Id int position;

    String sku;
    String name;
    String vatCategory;
    int quantity;
    BigDecimal unitPrice;
    BigDecimal discount;
    BigDecimal net;
    BigDecimal vatRate;
    String vatCountry;
    String taxBasis;
    BigDecimal vat;
    BigDecimal gross;
    BigDecimal vatPln;

    protected InvoiceLineRow() {}
}
