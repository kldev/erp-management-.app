package erp.invoicing.application;

import erp.invoicing.domain.Buyer;
import erp.invoicing.domain.Invoice;
import erp.invoicing.domain.InvoiceLine;
import erp.invoicing.domain.InvoiceStatus;
import erp.invoicing.domain.InvoiceTotals;
import erp.shared.application.Today;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import erp.shared.domain.VatNumberStatus;
import erp.tax.VatNumberCheck;
import erp.tax.VatNumbers;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** An invoice as a person sees it, with what is known about the VAT number of its buyer. */
@Service
public class ShowInvoice {

    /** Without a result the check is empty. */
    public record BuyerCheck(Optional<VatNumberCheck> result) {}

    /**
     * The check is empty when the VAT does not depend on it. The expected totals are there only for
     * a draft that would be sent with other ones than it shows.
     */
    public record Card(
            Invoices.Shown shown,
            Optional<BuyerCheck> buyerCheck,
            Optional<InvoiceTotals> expectedTotals) {}

    private final Invoices invoices;
    private final InvoiceTaxes taxes;
    private final VatNumbers vatNumbers;
    private final Today today;

    ShowInvoice(Invoices invoices, InvoiceTaxes taxes, VatNumbers vatNumbers, Today today) {
        this.invoices = invoices;
        this.taxes = taxes;
        this.vatNumbers = vatNumbers;
        this.today = today;
    }

    public Result<Card> handle(UUID id) {
        return invoices.show(id)
                .map(shown -> Result.ok(toCard(shown)))
                .orElseGet(() -> Result.refused(GeneralErrors.NOT_FOUND));
    }

    private Card toCard(Invoices.Shown shown) {
        var invoice = shown.invoice();
        var draft = invoice.status() == InvoiceStatus.DRAFT;
        // A cancelled draft has no issue date, and nobody will ever need its check.
        var day = draft ? today.date() : invoice.issueDate();
        return new Card(
                shown,
                day == null ? Optional.empty() : buyerCheck(invoice, shown.buyer(), day),
                draft ? expectedTotals(invoice, shown.buyer(), day) : Optional.empty());
    }

    /** A sent invoice shows the result of its issue date, on which its VAT was based. */
    private Optional<BuyerCheck> buyerCheck(Invoice invoice, Buyer buyer, LocalDate day) {
        return InvoiceTaxes.needsVatNumber(invoice.deliveryCountry(), buyer)
                ? Optional.of(new BuyerCheck(vatNumbers.find(day, buyer.taxNumber())))
                : Optional.empty();
    }

    private Optional<InvoiceTotals> expectedTotals(Invoice invoice, Buyer buyer, LocalDate day) {
        var sale = taxes.saleTo(invoice.deliveryCountry(), buyer, day);
        // Such a draft cannot be sent now, so there is nothing to expect.
        if (!sale.hasRules()
                || (sale.needsVatNumber() && sale.vatNumber() == VatNumberStatus.NOT_CHECKED)) {
            return Optional.empty();
        }
        var items = invoice.items();
        var totals = InvoiceTotals.of(InvoiceLine.of(items, taxes.of(day, sale, items)));
        return Optional.of(totals).filter(expected -> !expected.equals(invoice.totals()));
    }
}
