package erp.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The VAT of one line of a document: the rate in percent, the country it comes from and why. */
public record TaxDecision(BigDecimal rate, CountryCode country, TaxBasis basis) {

    private static final int DECIMALS = 2;

    /** The same scale everywhere, so equal rates are equal objects. */
    public TaxDecision {
        rate = rate.setScale(DECIMALS, RoundingMode.UNNECESSARY);
    }
}
