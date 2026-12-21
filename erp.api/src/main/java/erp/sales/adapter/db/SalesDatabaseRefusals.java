package erp.sales.adapter.db;

import erp.sales.domain.OrderErrors;
import erp.sales.domain.SalesErrors;
import erp.shared.adapter.db.DatabaseRefusal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cases that only the database can decide between concurrent requests. */
@Configuration
class SalesDatabaseRefusals {

    @Bean
    DatabaseRefusal customerTaxNumberTaken() {
        return DatabaseRefusal.forConstraint(
                "ux_customer_tax_number", SalesErrors.TAX_NUMBER_TAKEN);
    }

    @Bean
    DatabaseRefusal orderKeyAlreadyUsed() {
        return DatabaseRefusal.forConstraint("ux_order_request_key", OrderErrors.KEY_ALREADY_USED);
    }
}
