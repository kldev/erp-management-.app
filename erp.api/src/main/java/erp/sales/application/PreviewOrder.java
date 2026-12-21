package erp.sales.application;

import erp.inventory.DocumentStock;
import erp.sales.domain.OrderLine;
import erp.sales.domain.OrderLineDraft;
import erp.shared.domain.Checks;
import erp.shared.domain.Money;
import erp.shared.domain.Result;
import java.util.List;
import org.springframework.stereotype.Service;

/** Counts an order the same way as when it is saved, but saves nothing. */
@Service
public class PreviewOrder {

    /** Missing goods or an inactive product are no refusal here, only something to be shown. */
    public record Line(OrderLine line, int stock, boolean active) {}

    public record Preview(List<Line> lines, Money netTotal) {}

    private final OrderProducts orderProducts;
    private final DocumentStock stock;

    PreviewOrder(OrderProducts orderProducts, DocumentStock stock) {
        this.orderProducts = orderProducts;
        this.stock = stock;
    }

    public Result<Preview> handle(List<OrderLineDraft.Input> input) {
        var checks = new Checks();
        var drafts = OrderLineDraft.check(checks, input);
        var products = orderProducts.find(checks, drafts);
        if (checks.failed()) {
            return checks.refused();
        }
        var quantities = stock.quantities(products.keySet());
        var lines =
                drafts.stream()
                        .map(draft -> {
                            var product = products.get(draft.productId());
                            return new Line(
                                    OrderLine.of(product, draft.quantity(), draft.discount()),
                                    quantities.getOrDefault(product.id(), 0),
                                    product.active());
                        })
                        .toList();
        return Result.ok(
                new Preview(lines, OrderLine.total(lines.stream().map(Line::line).toList())));
    }
}
