package erp.tax.domain;

import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxBasis;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.VatCategory;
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

    public TaxDecision decide(LocalDate date, CountryCode deliveryCountry, VatCategory category) {
        // Orders to other countries are refused much earlier, so this would be a bug.
        if (!deliveryCountry.equals(CountryCode.POLAND)) {
            throw new IllegalArgumentException("No VAT rules for a delivery to " + deliveryCountry);
        }
        return new TaxDecision(
                rate(date, CountryCode.POLAND, category).rate(),
                CountryCode.POLAND,
                TaxBasis.DOMESTIC);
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
