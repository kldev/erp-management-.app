package erp.sales.application;

import erp.sales.domain.CustomerIdentity;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import erp.shared.domain.TaxNumber;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Who the customer is: the kind, the name and the tax number. */
@Service
public class ChangeCustomerDetails {

    private final Customers customers;
    private final AggregateChange change;

    ChangeCustomerDetails(Customers customers, AggregateChange change) {
        this.customers = customers;
        this.change = change;
    }

    public Result<Long> handle(
            UUID id, Long version, String kind, String name, TaxNumber.Input taxNumber) {
        var checks = new Checks();
        checks.required("version", version);
        var checked = CustomerIdentity.check(checks, kind, name, taxNumber);
        return change.apply(
                checks,
                () -> customers.find(id),
                customer -> customer.changeIdentity(checked),
                customer -> customers.saveIdentity(customer, version));
    }
}
