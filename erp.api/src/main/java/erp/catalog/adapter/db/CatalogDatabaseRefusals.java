package erp.catalog.adapter.db;

import erp.catalog.domain.CatalogErrors;
import erp.shared.adapter.db.DatabaseRefusal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cases that only the database can decide between concurrent requests. */
@Configuration
class CatalogDatabaseRefusals {

    @Bean
    DatabaseRefusal categoryNameTaken() {
        return DatabaseRefusal.forConstraint("ux_category_name", CatalogErrors.CATEGORY_NAME_TAKEN);
    }

    @Bean
    DatabaseRefusal productSkuTaken() {
        return DatabaseRefusal.forConstraint("ux_product_sku", CatalogErrors.SKU_TAKEN);
    }
}
