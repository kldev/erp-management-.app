package erp.tax.adapter.db;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the view app.vat_number_check_list. Extends Repository, not JpaRepository, so there is no
 * save.
 */
@Transactional(readOnly = true)
interface VatNumberCheckListView
        extends Repository<VatNumberCheckListRow, VatNumberCheckListRow.Key> {

    /** Two countries may have the same number, so the country has to be compared later. */
    List<VatNumberCheckListRow> findByCheckedOnAndNumberIn(
            LocalDate checkedOn, Collection<String> numbers);
}
