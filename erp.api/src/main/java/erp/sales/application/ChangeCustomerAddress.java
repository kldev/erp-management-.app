package erp.sales.application;

import erp.sales.domain.CustomerDetails;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Address;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ChangeCustomerAddress {

    private final Customers customers;
    private final AggregateChange change;

    ChangeCustomerAddress(Customers customers, AggregateChange change) {
        this.customers = customers;
        this.change = change;
    }

    public Result<Long> handle(UUID id, Long version, Address.Input address) {
        var checks = new Checks();
        checks.required("version", version);
        var checked = CustomerDetails.checkAddress(checks, address);
        return change.apply(
                checks,
                () -> customers.find(id),
                customer -> customer.changeAddress(checked),
                customer -> customers.saveAddress(customer, version));
    }
}
