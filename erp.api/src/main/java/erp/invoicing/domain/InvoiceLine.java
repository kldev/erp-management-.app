package erp.invoicing.domain;

import erp.shared.domain.ExchangeRate;
import erp.shared.domain.Money;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.VatCategory;
import java.util.List;
import java.util.Map;

/**
 * An item with its VAT, rounded here once. All totals only add what the lines show. The VAT in PLN
 * is only on a sent invoice in another currency, otherwise it is null.
 */
public record InvoiceLine(
        InvoiceItem item, TaxDecision tax, Money vat, Money gross, Money vatInPln) {

    /** The net amount is never counted again, so it stays the same as on the order. */
    public static InvoiceLine of(InvoiceItem item, TaxDecision tax) {
        var vat = item.net().times(tax.rate().movePointLeft(2));
        return new InvoiceLine(item, tax, vat, item.net().plus(vat), null);
    }

    /** The amounts in the currency of the invoice stay. */
    InvoiceLine at(ExchangeRate rate) {
        return new InvoiceLine(item, tax, vat, gross, rate.toPln(vat));
    }

    /** There is a decision for every category of the items. */
    public static List<InvoiceLine> of(
            List<InvoiceItem> items, Map<VatCategory, TaxDecision> taxes) {
        return items.stream().map(item -> of(item, taxes.get(item.vatCategory()))).toList();
    }
}
