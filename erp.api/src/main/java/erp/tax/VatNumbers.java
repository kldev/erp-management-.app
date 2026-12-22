package erp.tax;

import erp.shared.domain.TaxNumber;
import erp.shared.domain.VatNumberStatus;
import java.time.LocalDate;
import java.util.Collection;

/** What is known about the EU VAT numbers of customers. */
public interface VatNumbers {

    /**
     * Only reads what is already saved, so it never waits for VIES. A result of another day does
     * not count.
     */
    VatNumberStatus statusOn(LocalDate day, TaxNumber number);

    /**
     * Asks VIES about the numbers without a result of today and saves the answers. A number without
     * an answer stays without a result, and for a while it is not asked about again. Must not be
     * called in a transaction.
     */
    void check(Collection<TaxNumber> numbers);
}
