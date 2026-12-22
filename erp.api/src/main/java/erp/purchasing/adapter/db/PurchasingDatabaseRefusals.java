package erp.purchasing.adapter.db;

import erp.purchasing.domain.PurchaseOrderErrors;
import erp.purchasing.domain.SupplierErrors;
import erp.shared.adapter.db.DatabaseRefusal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cases that only the database can decide between concurrent requests. */
@Configuration
class PurchasingDatabaseRefusals {

    @Bean
    DatabaseRefusal supplierTaxNumberTaken() {
        return DatabaseRefusal.forConstraint(
                "ux_supplier_tax_number", SupplierErrors.TAX_NUMBER_TAKEN);
    }

    @Bean
    DatabaseRefusal purchaseOrderKeyAlreadyUsed() {
        return DatabaseRefusal.forConstraint(
                "ux_purchase_order_request_key", PurchaseOrderErrors.KEY_ALREADY_USED);
    }
}
