package erp.purchasing.application;

import erp.purchasing.domain.PurchaseOrder;
import erp.purchasing.domain.PurchaseOrderLine;
import erp.purchasing.domain.PurchaseOrderLineDraft;
import erp.shared.domain.Checks;
import erp.shared.domain.Money;
import erp.shared.domain.Result;
import java.util.List;
import org.springframework.stereotype.Service;

/** Counts a purchase the same way as when it is saved, but saves nothing. */
@Service
public class PreviewPurchaseOrder {

    /** An inactive product is no refusal here, only something to be shown. */
    public record Line(PurchaseOrderLine line, boolean active) {}

    public record Preview(List<Line> lines, Money netTotal, boolean needsAnotherApprover) {}

    private final PurchaseReferences references;
    private final ApprovalLimit limit;

    PreviewPurchaseOrder(PurchaseReferences references, ApprovalLimit limit) {
        this.references = references;
        this.limit = limit;
    }

    public Result<Preview> handle(List<PurchaseOrderLineDraft.Input> input) {
        var checks = new Checks();
        var drafts = PurchaseOrderLineDraft.check(checks, input);
        var products = references.findProducts(checks, drafts);
        if (checks.failed()) {
            return checks.refused();
        }
        var lines = PurchaseOrderLine.of(drafts, products);
        var total = PurchaseOrderLine.total(lines);
        return Result.ok(
                new Preview(
                        lines.stream()
                                .map(line ->
                                        new Line(line, products.get(line.productId()).active()))
                                .toList(),
                        total,
                        PurchaseOrder.needsAnotherPerson(total, limit.forAuthor())));
    }
}
