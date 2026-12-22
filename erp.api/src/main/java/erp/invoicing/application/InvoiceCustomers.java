package erp.invoicing.application;

import erp.sales.Buyers;
import erp.sales.Buyers.BuyerData;
import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Finds the customer that a request names. */
@Component
class InvoiceCustomers {

    private final Buyers buyers;

    InvoiceCustomers(Buyers buyers) {
        this.buyers = buyers;
    }

    /** Empty only when a check has failed. */
    Optional<BuyerData> find(Checks checks, UUID customerId) {
        if (customerId == null) {
            return Optional.empty();
        }
        var customer = buyers.find(customerId);
        if (customer.isEmpty()) {
            checks.add("customerId", GeneralErrors.UNKNOWN_REFERENCE);
        }
        return customer;
    }
}
