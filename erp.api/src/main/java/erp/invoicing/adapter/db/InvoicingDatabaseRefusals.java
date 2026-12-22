package erp.invoicing.adapter.db;

import erp.invoicing.domain.InvoiceErrors;
import erp.shared.adapter.db.DatabaseRefusal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Cases that only the database can decide between concurrent requests. */
@Configuration
class InvoicingDatabaseRefusals {

    @Bean
    DatabaseRefusal orderAlreadyInvoiced() {
        return DatabaseRefusal.forConstraint(
                "ux_invoice_active_order", InvoiceErrors.ORDER_ALREADY_INVOICED);
    }
}
