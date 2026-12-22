package erp.purchasing.domain;

import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Keeps its own copy of the product, so a later change in the catalog does not touch it. */
public record PurchaseOrderLine(
        UUID productId,
        String sku,
        String productName,
        VatCategory vatCategory,
        int quantity,
        Money unitCost,
        Money net) {

    /** All the products are known. */
    public static List<PurchaseOrderLine> of(
            List<PurchaseOrderLineDraft> drafts, Map<UUID, PurchasedProduct> products) {
        return drafts.stream().map(draft -> of(products.get(draft.productId()), draft)).toList();
    }

    public static Money total(List<PurchaseOrderLine> lines) {
        return lines.stream()
                .map(PurchaseOrderLine::net)
                .reduce(Money.zero(Currency.PLN), Money::plus);
    }

    /** What the person gave, without what came from the catalog. */
    PurchaseOrderLineDraft draft() {
        return new PurchaseOrderLineDraft(productId, quantity, unitCost);
    }

    private static PurchaseOrderLine of(PurchasedProduct product, PurchaseOrderLineDraft draft) {
        return new PurchaseOrderLine(
                product.id(),
                product.sku(),
                product.name(),
                product.vatCategory(),
                draft.quantity(),
                draft.unitCost(),
                draft.unitCost().times(BigDecimal.valueOf(draft.quantity())));
    }
}
