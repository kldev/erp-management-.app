package erp.sales.application;

import erp.sales.domain.CustomerDetails;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ChangeCustomer {

    private final Customers customers;
    private final AggregateChange change;

    ChangeCustomer(Customers customers, AggregateChange change) {
        this.customers = customers;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, CustomerDetails.Input input) {
        var checks = new Checks();
        checks.required("version", version);
        var checked = CustomerDetails.check(checks, input);
        return change.apply(
                checks,
                () -> customers.find(id),
                customer -> customer.change(checked),
                customer -> customers.saveDetails(customer, version));
    }
}
