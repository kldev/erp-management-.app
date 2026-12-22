package erp.tax.domain;

import erp.shared.domain.CountryCode;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.TaxBasis;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.TaxedSale;
import erp.shared.domain.VatCategory;
import erp.shared.domain.VatNumberStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * Decides which VAT rate a sale has and why. What counts is where the goods go, not where the
 * customer comes from: a German company that collects its goods in Poland pays the Polish VAT.
 */
public record TaxPolicy(List<VatRate> rates) {

    public TaxPolicy {
        rates = List.copyOf(rates);
    }

    /**
     * A number that nobody has checked gives the Polish rate. That is enough for a draft, and an
     * invoice cannot be sent before the check.
     */
    public TaxDecision decide(LocalDate date, TaxedSale sale, VatCategory category) {
        // Such orders are refused much earlier, so this would be a bug.
        if (!hasRules(sale)) {
            throw new IllegalArgumentException("No VAT rules for " + sale);
        }
        if (sale.needsVatNumber() && sale.vatNumber() == VatNumberStatus.VALID) {
            return new TaxDecision(BigDecimal.ZERO, CountryCode.POLAND, TaxBasis.INTRA_EU_SUPPLY);
        }
        return new TaxDecision(
                rate(date, CountryCode.POLAND, category).rate(),
                CountryCode.POLAND,
                TaxBasis.DOMESTIC);
    }

    private static boolean hasRules(TaxedSale sale) {
        return sale.deliveryCountry().equals(CountryCode.POLAND)
                || (sale.deliveryCountry().isInEu() && sale.buyer() == CustomerKind.COMPANY);
    }

    private VatRate rate(LocalDate date, CountryCode country, VatCategory category) {
        return rates.stream()
                .filter(rate -> rate.country().equals(country) && rate.category() == category)
                .filter(rate -> !rate.validFrom().isAfter(date))
                .max(Comparator.comparing(VatRate::validFrom))
                .orElseThrow(() ->
                        new IllegalStateException(
                                "No %s VAT rate in %s on %s"
                                        .formatted(category.code(), country.value(), date)));
    }
}
