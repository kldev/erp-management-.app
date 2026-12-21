package erp.sales.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** What the person chose. Everything else about the line comes from the catalog. */
public record OrderLineDraft(UUID productId, int quantity, Discount discount) {

    public static final int MAX_LINES = 100;
    public static final int MAX_QUANTITY = 1_000_000;

    /** As it came in a request. */
    public record Input(UUID productId, Integer quantity, String discount) {}

    /**
     * Keeps the order and the number of lines, so an error can point at its line. The result is
     * valid only when no check failed.
     */
    public static List<OrderLineDraft> check(Checks checks, List<Input> lines) {
        if (lines == null || lines.isEmpty()) {
            checks.add("lines", OrderErrors.NO_LINES);
            return List.of();
        }
        if (lines.size() > MAX_LINES) {
            checks.add("lines", GeneralErrors.OUT_OF_RANGE);
            return List.of();
        }
        var drafts = new ArrayList<OrderLineDraft>();
        var seen = new HashSet<UUID>();
        for (var line : lines) {
            var given = line == null ? new Input(null, null, null) : line;
            var field = field(drafts.size());
            if (given.productId() == null) {
                checks.add(field + ".productId", GeneralErrors.REQUIRED);
            } else if (!seen.add(given.productId())) {
                checks.add(field + ".productId", OrderErrors.DUPLICATE_PRODUCT);
            }
            drafts.add(
                    new OrderLineDraft(
                            given.productId(),
                            checkQuantity(checks, field + ".quantity", given.quantity()),
                            Discount.check(checks, field + ".discount", given.discount())));
        }
        return List.copyOf(drafts);
    }

    /** Lines without a product already have their error. */
    public static void checkProductsExist(
            Checks checks, List<OrderLineDraft> lines, Set<UUID> known) {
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
