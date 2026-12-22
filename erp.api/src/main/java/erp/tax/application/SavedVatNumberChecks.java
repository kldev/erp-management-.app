package erp.tax.application;

import erp.shared.domain.TaxNumber;
import erp.tax.VatNumberCheck;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;

public interface SavedVatNumberChecks {

    /** Numbers without a result of this day are not in the map. */
    Map<TaxNumber, VatNumberCheck> find(LocalDate day, Collection<TaxNumber> numbers);

    /** Does nothing when the number already has a result of this day. */
    void save(LocalDate day, TaxNumber number, boolean valid);

    /** Like a valid result, but from the current person. */
    void confirm(LocalDate day, TaxNumber number, String note);
}
