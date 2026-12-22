package erp.purchasing.adapter.web;

import erp.purchasing.domain.PurchaseOrderErrors;
import erp.purchasing.domain.SupplierErrors;
import erp.shared.adapter.web.RefusalCodes;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Adds what the description cannot learn from types: which texts are codes. */
@Configuration
class PurchasingApiDescription {

    @Bean
    RefusalCodes supplierRefusalCodes() {
        return RefusalCodes.of(SupplierErrors.class);
    }

    @Bean
    RefusalCodes purchaseOrderRefusalCodes() {
        return RefusalCodes.of(PurchaseOrderErrors.class);
    }
}
