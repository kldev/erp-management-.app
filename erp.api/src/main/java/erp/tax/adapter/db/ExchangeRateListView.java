package erp.tax.adapter.db;

import java.util.Optional;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the view app.exchange_rate_list. Extends Repository, not JpaRepository, so there is no
 * save.
 */
@Transactional(readOnly = true)
interface ExchangeRateListView extends Repository<ExchangeRateListRow, ExchangeRateListRow.Key> {

    Optional<ExchangeRateListRow> findById(ExchangeRateListRow.Key key);
}
