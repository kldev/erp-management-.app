package erp.invoicing.domain;

import erp.shared.domain.Money;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.VatCategory;
import java.util.List;
import java.util.Map;

/** An item with its VAT, rounded here once. All totals only add what the lines show. */
public record InvoiceLine(InvoiceItem item, TaxDecision tax, Money vat, Money gross) {

    /** The net amount is never counted again, so it stays the same as on the order. */
    public static InvoiceLine of(InvoiceItem item, TaxDecision tax) {
        var vat = item.net().times(tax.rate().movePointLeft(2));
        return new InvoiceLine(item, tax, vat, item.net().plus(vat));
    }

    /** There is a decision for every category of the items. */
    public static List<InvoiceLine> of(
            List<InvoiceItem> items, Map<VatCategory, TaxDecision> taxes) {
        return items.stream().map(item -> of(item, taxes.get(item.vatCategory()))).toList();
    }
}
