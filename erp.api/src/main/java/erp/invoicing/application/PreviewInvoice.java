package erp.invoicing.application;

import erp.invoicing.domain.InvoiceItem;
import erp.invoicing.domain.InvoiceLine;
import erp.invoicing.domain.InvoiceTotals;
import erp.shared.application.Today;
import erp.shared.domain.Checks;
import erp.shared.domain.CountryCode;
import erp.shared.domain.Currency;
import erp.shared.domain.Result;
import java.util.List;
import org.springframework.stereotype.Service;

/** Counts an invoice without an order the same way as when it is saved, but saves nothing. */
@Service
public class PreviewInvoice {

    public record Preview(List<InvoiceLine> lines, InvoiceTotals totals) {}

    private final InvoiceTaxes taxes;
    private final Today today;

    PreviewInvoice(InvoiceTaxes taxes, Today today) {
        this.taxes = taxes;
        this.today = today;
    }

    public Result<Preview> handle(String currencyCode, List<InvoiceItem.Input> input) {
        var checks = new Checks();
        var currency = Currency.check(checks, "currency", currencyCode);
        var items = InvoiceItem.check(checks, currency, input);
        if (checks.failed()) {
            return checks.refused();
        }
        var lines = InvoiceLine.of(items, taxes.of(today.date(), CountryCode.POLAND, items));
        return Result.ok(new Preview(lines, InvoiceTotals.of(lines)));
    }
}
