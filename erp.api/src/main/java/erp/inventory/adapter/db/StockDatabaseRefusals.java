package erp.inventory.adapter.db;

import erp.inventory.domain.StockErrors;
import erp.shared.adapter.db.DatabaseRefusal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cases that only the database can decide between concurrent requests. */
@Configuration
class StockDatabaseRefusals {

    @Bean
    DatabaseRefusal notEnoughStock() {
        return DatabaseRefusal.forState(DbDocumentStock.NOT_ENOUGH, StockErrors.NOT_ENOUGH);
    }
}
