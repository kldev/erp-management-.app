package erp.catalog.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.regex.Pattern;

/** Checked data of a product. The price and the cost are net, for one piece. */
public record ProductDetails(
        String sku,
        String name,
        String description,
        UUID categoryId,
        Money price,
        Money cost,
        VatCategory vatCategory,
        int lowStockThreshold) {

    public static final int MAX_SKU = 40;
    public static final int MAX_NAME = 200;
    public static final int MAX_DESCRIPTION = 2000;
    public static final int MAX_THRESHOLD = 1_000_000;
    private static final BigDecimal MAX_PRICE = new BigDecimal("9999999.99");

    /** Plain letters only, so anybody can type the code from a label. */
    private static final Pattern SKU = Pattern.compile("[A-Za-z0-9._/-]+");

    /** As it came in a request. */
    public record Input(
            String sku,
            String name,
            String description,
            UUID categoryId,
            Money.Input price,
            Money.Input cost,
            String vatCategory,
            Integer lowStockThreshold) {}

    /** The result is valid only when no check failed. */
    public static ProductDetails check(Checks checks, Input input) {
        checks.required("categoryId", input.categoryId());
        return new ProductDetails(
                checks.code("sku", input.sku(), MAX_SKU, SKU),
                checks.text("name", input.name(), MAX_NAME),
                checks.optionalLines("description", input.description(), MAX_DESCRIPTION),
                input.categoryId(),
                Money.check(checks, "price", input.price(), Currency.PLN, MAX_PRICE),
                Money.check(checks, "cost", input.cost(), Currency.PLN, MAX_PRICE),
                VatCategory.check(checks, "vatCategory", input.vatCategory()),
                checks.count("lowStockThreshold", input.lowStockThreshold(), MAX_THRESHOLD));
    }
}
