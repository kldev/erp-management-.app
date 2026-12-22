package erp.sales.application;

import erp.inventory.DocumentStock;
import erp.sales.domain.OrderLine;
import erp.sales.domain.OrderLineDraft;
import erp.shared.application.Today;
import erp.shared.domain.Checks;
import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Money;
import erp.shared.domain.Result;
import erp.tax.ExchangeRates;
import java.util.List;
import org.springframework.stereotype.Service;

/** Counts an order the same way as when it is saved, but saves nothing. */
@Service
public class PreviewOrder {

    /** Missing goods or an inactive product are no refusal here, only something to be shown. */
    public record Line(OrderLine line, int stock, boolean active) {}

    /** In PLN the exchange rate is null. */
    public record Preview(List<Line> lines, Money netTotal, ExchangeRate exchangeRate) {}

    private final OrderProducts orderProducts;
    private final DocumentStock stock;
    private final ExchangeRates exchangeRates;
    private final Today today;

    PreviewOrder(
            OrderProducts orderProducts,
            DocumentStock stock,
            ExchangeRates exchangeRates,
            Today today) {
        this.orderProducts = orderProducts;
        this.stock = stock;
        this.exchangeRates = exchangeRates;
        this.today = today;
    }

    public Result<Preview> handle(String currencyCode, List<OrderLineDraft.Input> input) {
        var checks = new Checks();
        var currency = Currency.check(checks, "currency", currencyCode);
        var drafts = OrderLineDraft.check(checks, input);
        var products = orderProducts.find(checks, drafts);
        if (checks.failed()) {
            return checks.refused();
        }
        var rate = exchangeRates.forDocumentsOf(today.date(), currency);
        if (currency != Currency.PLN && rate.isEmpty()) {
            return Result.refused(GeneralErrors.EXCHANGE_RATE_MISSING);
        }
        var quantities = stock.quantities(products.keySet());
        var lines =
                drafts.stream()
                        .map(draft -> {
                            var product = products.get(draft.productId()).pricedAt(rate);
                            return new Line(
                                    OrderLine.of(product, draft.quantity(), draft.discount()),
                                    quantities.getOrDefault(product.id(), 0),
                                    product.active());
                        })
                        .toList();
        return Result.ok(
                new Preview(
                        lines,
                        OrderLine.total(lines.stream().map(Line::line).toList()),
                        rate.orElse(null)));
    }
}
