package erp.tax;

import erp.shared.domain.TaxDecision;
import erp.shared.domain.TaxedSale;
import erp.shared.domain.VatCategory;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;

/** The only source of VAT rates for documents of other modules. */
public interface Taxation {

    /**
     * One decision for each category. A sale without rules or a day without a rate is a bug in the
     * caller or in the data, not a refusal.
     */
    Map<VatCategory, TaxDecision> decide(
            LocalDate date, TaxedSale sale, Collection<VatCategory> categories);
}
