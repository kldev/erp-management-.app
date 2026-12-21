package erp.sales.domain;

import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Keeps its own copy of the product, so a later change in the catalog does not touch it. */
public record OrderLine(
        UUID productId,
        String sku,
        String productName,
        VatCategory vatCategory,
        int quantity,
        Money unitPrice,
        Discount discount,
        Money net) {

    /** A price of one piece after the discount is not a full amount, so nobody sees or saves it. */
    public static OrderLine of(SoldProduct product, int quantity, Discount discount) {
        return new OrderLine(
                product.id(),
                product.sku(),
                product.name(),
                product.vatCategory(),
                quantity,
                product.price(),
                discount,
                product.price().times(BigDecimal.valueOf(quantity).multiply(discount.remaining())));
    }

    /** The lines are already rounded, so the total is exactly what the document shows. */
    public static Money total(List<OrderLine> lines) {
        return lines.stream().map(OrderLine::net).reduce(Money.zero(Currency.PLN), Money::plus);
    }
}
