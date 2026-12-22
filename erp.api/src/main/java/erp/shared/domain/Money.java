package erp.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Objects;
import java.util.regex.Pattern;

/** An amount always has a currency and two decimal places, so equal amounts are equal objects. */
public record Money(BigDecimal amount, Currency currency) {

    private static final int DECIMALS = 2;
    private static final int MAX_LENGTH = 40;
    private static final Pattern NUMBER = Pattern.compile("-?[0-9]+(\\.[0-9]+)?");

    /** As it came in a request. The amount is a text, so no digit is lost on the way. */
    public record Input(String amount, String currency) {}

    /** Never rounds: an amount that is too precise is a bug here and a refusal in a request. */
    public Money {
        amount = amount.setScale(DECIMALS, RoundingMode.UNNECESSARY);
        Objects.requireNonNull(currency);
    }

    /** An amount from zero to the limit. The result is valid only when no check failed. */
    public static Money check(Checks checks, String field, Input input, BigDecimal max) {
        if (input == null || isBlank(input.amount()) || isBlank(input.currency())) {
            checks.add(field, GeneralErrors.REQUIRED);
            return zero(Currency.PLN);
        }
        var amount = checkAmount(checks, field, input.amount(), max);
        var currency =
                Arrays.stream(Currency.values())
                        .filter(known -> known.name().equals(input.currency()))
                        .findFirst();
        if (currency.isEmpty()) {
            checks.add(field, GeneralErrors.CURRENCY_NOT_SUPPORTED);
            return zero(Currency.PLN);
        }
        return new Money(amount, currency.get());
    }

    public static Money zero(Currency currency) {
        return new Money(BigDecimal.ZERO, currency);
    }

    /** Different currencies are a bug in the caller, not a refusal. */
    public Money plus(Money other) {
        if (currency != other.currency) {
            throw new IllegalArgumentException("Cannot add " + other + " to " + this);
        }
        return new Money(amount.add(other.amount), currency);
    }

    /** Rounds the result once, halves up, so the factor has to be exact. */
    public Money times(BigDecimal factor) {
        return new Money(
                amount.multiply(factor).setScale(DECIMALS, RoundingMode.HALF_UP), currency);
    }

    /** Different currencies are a bug in the caller, not a refusal. */
    public boolean isAtLeast(Money other) {
        if (currency != other.currency) {
            throw new IllegalArgumentException("Cannot compare " + this + " with " + other);
        }
        return amount.compareTo(other.amount) >= 0;
    }

    private static BigDecimal checkAmount(
            Checks checks, String field, String text, BigDecimal max) {
        if (!NUMBER.matcher(text).matches()) {
            checks.add(field, GeneralErrors.INVALID_FORMAT);
            return BigDecimal.ZERO;
        }
        // Reading a very long number is slow, and it could not be in the range anyway.
        if (text.length() <= MAX_LENGTH) {
            var amount = new BigDecimal(text);
            if (amount.scale() <= DECIMALS && amount.signum() >= 0 && amount.compareTo(max) <= 0) {
                return amount;
            }
        }
        checks.add(field, GeneralErrors.OUT_OF_RANGE);
        return BigDecimal.ZERO;
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
