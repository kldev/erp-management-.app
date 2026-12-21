package erp.sales.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/** From 0 to 100 percent with two decimal places, so equal discounts are equal objects. */
public record Discount(BigDecimal percent) {

    private static final int DECIMALS = 2;
    private static final int MAX_LENGTH = 40;
    private static final BigDecimal ALL = BigDecimal.valueOf(100);
    private static final Pattern NUMBER = Pattern.compile("-?[0-9]+(\\.[0-9]+)?");

    /** Below the limits, because creating it needs them. */
    public static final Discount NONE = new Discount(BigDecimal.ZERO);

    /** A wrong discount is a bug here and a refusal in a request. */
    public Discount {
        percent = percent.setScale(DECIMALS, RoundingMode.UNNECESSARY);
        if (!isInRange(percent)) {
            throw new IllegalArgumentException("Not a discount: " + percent);
        }
    }

    /** A missing one means no discount. The result is valid only when no check failed. */
    public static Discount check(Checks checks, String field, String text) {
        if (text == null || text.isBlank()) {
            return NONE;
        }
        if (!NUMBER.matcher(text).matches()) {
            checks.add(field, GeneralErrors.INVALID_FORMAT);
            return NONE;
        }
        // Reading a very long number is slow, and it could not be in the range anyway.
        if (text.length() <= MAX_LENGTH) {
            var percent = new BigDecimal(text);
            if (percent.scale() <= DECIMALS && isInRange(percent)) {
                return new Discount(percent);
            }
        }
        checks.add(field, OrderErrors.INVALID_DISCOUNT);
        return NONE;
    }

    /** The part of the price that is left to pay, from 0 to 1. Always exact. */
    BigDecimal remaining() {
        return ALL.subtract(percent).movePointLeft(2);
    }

    private static boolean isInRange(BigDecimal percent) {
        return percent.signum() >= 0 && percent.compareTo(ALL) <= 0;
    }
}
