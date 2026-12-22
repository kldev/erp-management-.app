package erp.invoicing.application;

import erp.invoicing.domain.InvoiceItem;
import erp.sales.Buyers.BuyerData;
import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.TaxedSale;
import erp.shared.domain.VatCategory;
import erp.shared.domain.VatNumberStatus;
import erp.tax.Taxation;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Asks for the VAT of every category that is on an invoice. */
@Component
class InvoiceTaxes {

    private final Taxation taxation;

    InvoiceTaxes(Taxation taxation) {
        this.taxation = taxation;
    }

    Map<VatCategory, TaxDecision> of(LocalDate date, TaxedSale sale, List<InvoiceItem> items) {
        // The invoice refuses such a sale. It cannot be asked first, because it may be sent
        // already, and then nothing about the customer matters.
        if (!sale.hasRules()) {
            return Map.of();
        }
        return taxation.decide(date, sale, items.stream().map(InvoiceItem::vatCategory).toList());
    }

    /** The customer as it is now, which may be different than when the goods were ordered. */
    static TaxedSale saleTo(CountryCode deliveryCountry, BuyerData customer) {
        var number = customer.taxNumber();
        return new TaxedSale(
                deliveryCountry,
                customer.kind(),
                number == null ? null : number.country(),
                VatNumberStatus.NOT_CHECKED);
    }
}
