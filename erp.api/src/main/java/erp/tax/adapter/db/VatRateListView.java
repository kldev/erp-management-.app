package erp.tax.adapter.db;

import java.util.List;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Reads the view app.vat_rate_list. Extends Repository, not JpaRepository, so there is no save. */
@Transactional(readOnly = true)
interface VatRateListView extends Repository<VatRateListRow, VatRateListRow.Key> {

    List<VatRateListRow> findAll();
}
