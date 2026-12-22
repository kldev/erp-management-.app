package erp.invoicing.application;

import erp.invoicing.domain.InvoiceItem;
import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.TaxedSale;
import erp.shared.domain.VatCategory;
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

    Map<VatCategory, TaxDecision> of(
            LocalDate date, CountryCode deliveryCountry, List<InvoiceItem> items) {
        // Orders to other countries are refused much earlier, so this would be a bug.
        if (!deliveryCountry.equals(CountryCode.POLAND)) {
            throw new IllegalArgumentException("No invoices for a delivery to " + deliveryCountry);
        }
        return taxation.decide(
                date, TaxedSale.inPoland(), items.stream().map(InvoiceItem::vatCategory).toList());
    }
}
