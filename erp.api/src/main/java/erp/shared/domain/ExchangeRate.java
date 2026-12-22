package erp.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

/**
 * How many PLN one unit of a foreign currency costs, with the table it was published in. Once fixed
 * on a document it never changes there. A document in PLN has none.
 */
public record ExchangeRate(
        Currency currency, BigDecimal rate, String table, LocalDate publishedOn) {

    private static final int RATE_DECIMALS = 4;
    private static final int MONEY_DECIMALS = 2;

    public ExchangeRate {
        Objects.requireNonNull(currency);
        Objects.requireNonNull(publishedOn);
        if (currency == Currency.PLN) {
            throw new IllegalArgumentException("PLN has no exchange rate");
        }
        if (rate.signum() <= 0) {
            throw new IllegalArgumentException("Not a rate: " + rate);
        }
        rate = rate.setScale(RATE_DECIMALS, RoundingMode.UNNECESSARY);
        if (table.isBlank()) {
            throw new IllegalArgumentException("A rate without a table number");
        }
    }

    /** Rounded once, halves up. */
    public Money toPln(Money amount) {
        require(amount, currency);
        return new Money(
                amount.amount().multiply(rate).setScale(MONEY_DECIMALS, RoundingMode.HALF_UP),
                Currency.PLN);
    }

    /** Rounded once, halves up. A price below half a cent becomes zero. */
    public Money fromPln(Money amount) {
        require(amount, Currency.PLN);
        return new Money(
                amount.amount().divide(rate, MONEY_DECIMALS, RoundingMode.HALF_UP), currency);
    }

    private static void require(Money amount, Currency expected) {
        if (amount.currency() != expected) {
            throw new IllegalArgumentException("Expected " + expected + " instead of " + amount);
        }
    }
}
