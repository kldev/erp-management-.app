package erp.tax.application;

import erp.shared.domain.TaxNumber;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;

public interface SavedVatNumberChecks {

    /** Whether the numbers are valid. Those without a result of this day are not in the map. */
    Map<TaxNumber, Boolean> find(LocalDate day, Collection<TaxNumber> numbers);

    /** Does nothing when the number already has a result of this day. */
    void save(LocalDate day, TaxNumber number, boolean valid);
}
