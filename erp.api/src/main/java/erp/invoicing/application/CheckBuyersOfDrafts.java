package erp.invoicing.application;

import erp.tax.VatNumbers;
import org.springframework.stereotype.Service;

/**
 * Has the VAT numbers checked before anybody sends the invoices, so sending never waits for VIES.
 */
@Service
public class CheckBuyersOfDrafts {

    private final Invoices invoices;
    private final VatNumbers vatNumbers;

    CheckBuyersOfDrafts(Invoices invoices, VatNumbers vatNumbers) {
        this.invoices = invoices;
        this.vatNumbers = vatNumbers;
    }

    public void handle() {
        vatNumbers.check(
                invoices.draftsAbroad().stream()
                        .filter(draft ->
                                InvoiceTaxes.needsVatNumber(draft.deliveryCountry(), draft.buyer()))
                        .map(draft -> draft.buyer().taxNumber())
                        .distinct()
                        .toList());
    }
}
