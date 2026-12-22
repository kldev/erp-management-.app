package erp.invoicing.application;

import erp.invoicing.domain.Buyer;
import erp.invoicing.domain.InvoiceItem;
import erp.sales.Buyers.BuyerData;
import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.TaxedSale;
import erp.shared.domain.VatCategory;
import erp.shared.domain.VatNumberStatus;
import erp.tax.Taxation;
import erp.tax.VatNumbers;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Asks for the VAT of every category that is on an invoice. */
@Component
class InvoiceTaxes {

    private final Taxation taxation;
    private final VatNumbers vatNumbers;

    InvoiceTaxes(Taxation taxation, VatNumbers vatNumbers) {
        this.taxation = taxation;
        this.vatNumbers = vatNumbers;
    }

    Map<VatCategory, TaxDecision> of(LocalDate date, TaxedSale sale, List<InvoiceItem> items) {
        // The invoice refuses such a sale. It cannot be asked first, because it may be sent
        // already, and then nothing about the customer matters.
        if (!sale.hasRules()) {
            return Map.of();
        }
        return taxation.decide(date, sale, items.stream().map(InvoiceItem::vatCategory).toList());
    }

    /**
     * The buyer as it is now, which may be different than when the goods were ordered, with what is
     * known on this day about its VAT number.
     */
    TaxedSale saleTo(CountryCode deliveryCountry, Buyer buyer, LocalDate day) {
        return needsVatNumber(deliveryCountry, buyer)
                ? sale(deliveryCountry, buyer, vatNumbers.statusOn(day, buyer.taxNumber()))
                : sale(deliveryCountry, buyer, VatNumberStatus.NOT_CHECKED);
    }

    static boolean needsVatNumber(CountryCode deliveryCountry, Buyer buyer) {
        return sale(deliveryCountry, buyer, VatNumberStatus.NOT_CHECKED).needsVatNumber();
    }

    private static TaxedSale sale(
            CountryCode deliveryCountry, Buyer buyer, VatNumberStatus vatNumber) {
        var number = buyer.taxNumber();
        return new TaxedSale(
                deliveryCountry, buyer.kind(), number == null ? null : number.country(), vatNumber);
    }

    static Buyer toBuyer(BuyerData customer) {
        return new Buyer(
                customer.kind(), customer.name(), customer.taxNumber(), customer.address());
    }
}
