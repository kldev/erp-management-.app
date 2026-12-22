package erp.invoicing.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.Currency;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Money;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** What is sold, before the VAT. Only an item from an order has a SKU and may have a discount. */
public record InvoiceItem(
        String sku,
        String name,
        VatCategory vatCategory,
        int quantity,
        Money unitPrice,
        BigDecimal discount,
        Money net) {

    public static final int MAX_LINES = 100;
    public static final int MAX_QUANTITY = 1_000_000;
    public static final int MAX_NAME = 200;
    private static final BigDecimal MAX_PRICE = new BigDecimal("9999999.99");
    private static final int DISCOUNT_DECIMALS = 2;

    /** As it came in a request. */
    public record Input(String name, String vatCategory, Integer quantity, Money.Input unitPrice) {}

    public InvoiceItem {
        discount = discount.setScale(DISCOUNT_DECIMALS, RoundingMode.UNNECESSARY);
    }

    /**
     * Items of an invoice without an order. Keeps their order and number, so an error can point at
     * its line. All prices are in the currency of the invoice. The result is valid only when no
     * check failed.
     */
    public static List<InvoiceItem> check(Checks checks, Currency currency, List<Input> lines) {
        if (lines == null || lines.isEmpty()) {
            checks.add("lines", InvoiceErrors.NO_LINES);
            return List.of();
        }
        if (lines.size() > MAX_LINES) {
            checks.add("lines", GeneralErrors.OUT_OF_RANGE);
            return List.of();
        }
        var items = new ArrayList<InvoiceItem>();
        for (var line : lines) {
            var given = line == null ? new Input(null, null, null, null) : line;
            items.add(check(checks, currency, "lines[" + items.size() + "].", given));
        }
        return List.copyOf(items);
    }

    private static InvoiceItem check(Checks checks, Currency currency, String field, Input given) {
        var name = checks.text(field + "name", given.name(), MAX_NAME);
        var category = VatCategory.check(checks, field + "vatCategory", given.vatCategory());
        var quantity = checkQuantity(checks, field + "quantity", given.quantity());
        var unitPrice =
                Money.check(checks, field + "unitPrice", given.unitPrice(), currency, MAX_PRICE);
        return new InvoiceItem(
                null,
                name,
                category,
                quantity,
                unitPrice,
                BigDecimal.ZERO,
                unitPrice.times(BigDecimal.valueOf(quantity)));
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
}
