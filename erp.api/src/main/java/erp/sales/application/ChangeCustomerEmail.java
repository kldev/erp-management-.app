package erp.sales.application;

import erp.sales.domain.CustomerDetails;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ChangeCustomerEmail {

    private final Customers customers;
    private final AggregateChange change;

    ChangeCustomerEmail(Customers customers, AggregateChange change) {
        this.customers = customers;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, String email) {
        var checks = new Checks();
        checks.required("version", version);
        var checked = CustomerDetails.checkEmail(checks, email);
        return change.apply(
                checks,
                () -> customers.find(id),
                customer -> customer.changeEmail(checked),
                customer -> customers.saveEmail(customer, version));
    }
}
