package erp.inventory.adapter.web;

import erp.inventory.domain.StockErrors;
import erp.shared.adapter.web.RefusalCodes;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Adds what the description cannot learn from types: which texts are codes. */
@Configuration
class InventoryApiDescription {

    @Bean
    RefusalCodes inventoryRefusalCodes() {
        return RefusalCodes.of(StockErrors.class);
    }
}
