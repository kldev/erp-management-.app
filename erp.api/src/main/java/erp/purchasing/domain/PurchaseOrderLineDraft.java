package erp.purchasing.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.Currency;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Money;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** What the person gave. Everything else about the line comes from the catalog. */
public record PurchaseOrderLineDraft(UUID productId, int quantity, Money unitCost) {

    public static final int MAX_LINES = 100;
    public static final int MAX_QUANTITY = 1_000_000;
    private static final BigDecimal MAX_COST = new BigDecimal("9999999.99");

    /** As it came in a request. */
    public record Input(UUID productId, Integer quantity, Money.Input unitCost) {}

    /**
     * Keeps the order and the number of lines, so an error can point at its line. All costs are in
     * the currency of the purchase. The result is valid only when no check failed.
     */
    public static List<PurchaseOrderLineDraft> check(
            Checks checks, Currency currency, List<Input> lines) {
        if (lines == null || lines.isEmpty()) {
            checks.add("lines", PurchaseOrderErrors.NO_LINES);
            return List.of();
        }
        if (lines.size() > MAX_LINES) {
            checks.add("lines", GeneralErrors.OUT_OF_RANGE);
            return List.of();
        }
        var drafts = new ArrayList<PurchaseOrderLineDraft>();
        var seen = new HashSet<UUID>();
        for (var line : lines) {
            var given = line == null ? new Input(null, null, null) : line;
            var field = field(drafts.size());
            if (given.productId() == null) {
                checks.add(field + ".productId", GeneralErrors.REQUIRED);
            } else if (!seen.add(given.productId())) {
                checks.add(field + ".productId", PurchaseOrderErrors.DUPLICATE_PRODUCT);
            }
            drafts.add(
                    new PurchaseOrderLineDraft(
                            given.productId(),
                            checkQuantity(checks, field + ".quantity", given.quantity()),
                            Money.check(
                                    checks,
                                    field + ".unitCost",
                                    given.unitCost(),
                                    currency,
                                    MAX_COST)));
        }
        return List.copyOf(drafts);
    }

    /** Lines without a product already have their error. */
    public static void checkProductsExist(
            Checks checks, List<PurchaseOrderLineDraft> lines, Set<UUID> known) {
        for (var i = 0; i < lines.size(); i++) {
            var productId = lines.get(i).productId();
            if (productId != null && !known.contains(productId)) {
                checks.add(field(i) + ".productId", GeneralErrors.UNKNOWN_REFERENCE);
            }
        }
    }

    private static int checkQuantity(Checks checks, String field, Integer quantity) {
        if (quantity == null) {
            checks.add(field, GeneralErrors.REQUIRED);
            return 1;
        }
        if (quantity < 1 || quantity > MAX_QUANTITY) {
            checks.add(field, GeneralErrors.OUT_OF_RANGE);
        }
        return quantity;
    }

    private static String field(int index) {
        return "lines[" + index + "]";
    }
}
