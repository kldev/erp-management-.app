package erp.catalog.adapter.web;

import erp.catalog.domain.CatalogErrors;
import erp.shared.adapter.web.RefusalCodes;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class CatalogApiDescription {

    @Bean
    RefusalCodes catalogRefusalCodes() {
        return RefusalCodes.of(CatalogErrors.class);
    }
}
