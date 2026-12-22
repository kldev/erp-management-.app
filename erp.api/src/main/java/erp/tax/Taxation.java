package erp.tax;

import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxDecision;
import erp.shared.domain.VatCategory;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;

/** The only source of VAT rates for documents of other modules. */
public interface Taxation {

    /**
     * One decision for each category. A country or a day without a rate is a bug in the caller or
     * in the data, not a refusal.
     */
    Map<VatCategory, TaxDecision> decide(
            LocalDate date, CountryCode deliveryCountry, Collection<VatCategory> categories);
}
