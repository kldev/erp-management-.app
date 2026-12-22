package erp.invoicing.application;

import erp.invoicing.domain.InvoiceItem;
import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxDecision;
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
        return taxation.decide(
                date, deliveryCountry, items.stream().map(InvoiceItem::vatCategory).toList());
    }
}
