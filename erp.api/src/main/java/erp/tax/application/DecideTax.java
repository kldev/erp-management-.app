package erp.tax.application;

import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.VatCategory;
import erp.tax.Taxation;
import erp.tax.domain.TaxPolicy;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
class DecideTax implements Taxation {

    private final VatRates rates;

    DecideTax(VatRates rates) {
        this.rates = rates;
    }

    @Override
    public Map<VatCategory, TaxDecision> decide(
            LocalDate date, CountryCode deliveryCountry, Collection<VatCategory> categories) {
        var policy = new TaxPolicy(rates.findAll());
        return categories.stream()
                .distinct()
                .collect(
                        Collectors.toMap(
                                Function.identity(),
                                category -> policy.decide(date, deliveryCountry, category)));
    }
}
