package erp.tax;

import erp.shared.domain.TaxNumber;
import erp.shared.domain.VatNumberStatus;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;

/** What is known about the EU VAT numbers of customers. */
public interface VatNumbers {

    /**
     * Only reads what is already saved, so it never waits for VIES. A result of another day does
     * not count.
     */
    Optional<VatNumberCheck> find(LocalDate day, TaxNumber number);

    default VatNumberStatus statusOn(LocalDate day, TaxNumber number) {
        return find(day, number).map(VatNumberCheck::status).orElse(VatNumberStatus.NOT_CHECKED);
    }

    /**
     * Needs an open write session. Saves that the current person has checked the number in another
     * way. Does nothing when the day already has a result, so it has to be read afterwards.
     */
    void confirm(LocalDate day, TaxNumber number, String note);

    /**
     * Asks VIES about the numbers without a result of today and saves the answers. A number without
     * an answer stays without a result, and for a while it is not asked about again. Must not be
     * called in a transaction.
     */
    void check(Collection<TaxNumber> numbers);
}
