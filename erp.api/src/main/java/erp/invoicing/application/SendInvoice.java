package erp.invoicing.application;

import erp.invoicing.application.Invoices.Numbered;
import erp.invoicing.domain.Buyer;
import erp.invoicing.domain.Invoice;
import erp.sales.Buyers;
import erp.sales.Buyers.BuyerData;
import erp.shared.application.Today;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Money;
import erp.shared.domain.Result;
import erp.tax.ExchangeRates;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Gives a draft its number and date, and fixes the buyer, the VAT and the exchange rate. No e-mail
 * is sent.
 */
@Service
public class SendInvoice {

    /** The total may differ from the draft, when a VAT rate has changed since then. */
    public record Sent(String number, Money grossTotal, long version) {}

    private final Invoices invoices;
    private final Buyers buyers;
    private final InvoiceTaxes taxes;
    private final ExchangeRates exchangeRates;
    private final Today today;
    private final WriteSession writeSession;

    SendInvoice(
            Invoices invoices,
            Buyers buyers,
            InvoiceTaxes taxes,
            ExchangeRates exchangeRates,
            Today today,
            WriteSession writeSession) {
        this.invoices = invoices;
        this.buyers = buyers;
        this.taxes = taxes;
        this.exchangeRates = exchangeRates;
        this.today = today;
        this.writeSession = writeSession;
    }

    public Result<Sent> handle(UUID id, Long version) {
        var checks = new Checks();
        checks.required("version", version);
        if (checks.failed()) {
            return checks.refused();
        }
        var found = invoices.find(id);
        if (found.isEmpty()) {
            return Result.refused(GeneralErrors.NOT_FOUND);
        }
        var current = found.get();
        return switch (decide(current)) {
            case Result.Refused<Invoice>(var refusal) -> Result.refused(refusal);
            // Already sent: the same answer without a write, also with an old version.
            case Result.Ok<Invoice>(var sent) when sent.equals(current) ->
                    Result.ok(new Sent(sent.number(), sent.totals().gross(), sent.version()));
            case Result.Ok<Invoice>(var sent) -> {
                Numbered saved = writeSession.execute(() -> invoices.saveSent(sent, version));
                yield Result.ok(new Sent(saved.number(), sent.totals().gross(), saved.version()));
            }
        };
    }

    /** Everything is read once for one day, so the date, the rates and the number agree. */
    private Result<Invoice> decide(Invoice invoice) {
        var day = today.date();
        var customer = buyers.find(invoice.customerId()).orElseThrow();
        var sale = InvoiceTaxes.saleTo(invoice.deliveryCountry(), customer);
        return invoice.send(
                day,
                toBuyer(customer),
                sale,
                taxes.of(day, sale, invoice.items()),
                exchangeRates.forDocumentsOf(day, invoice.currency()));
    }

    private static Buyer toBuyer(BuyerData customer) {
        return new Buyer(
                customer.kind(), customer.name(), customer.taxNumber(), customer.address());
    }
}
