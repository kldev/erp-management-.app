package erp.sales.application;

import erp.sales.domain.Customer;
import erp.shared.application.AggregateChange;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Service;

@Service
public class ChangeCustomerStatus {

    private final Customers customers;
    private final AggregateChange change;

    ChangeCustomerStatus(Customers customers, AggregateChange change) {
        this.customers = customers;
        this.change = change;
    }

    public Result<Long> activate(UUID id, Long version) {
        return apply(id, version, Customer::activate);
    }

    public Result<Long> deactivate(UUID id, Long version) {
        return apply(id, version, Customer::deactivate);
    }

    private Result<Long> apply(
            UUID id, Long version, Function<Customer, Result<Customer>> decision) {
        var checks = new Checks();
        checks.required("version", version);
        return change.apply(
                checks,
                () -> customers.find(id),
                decision,
                customer -> customers.saveStatus(customer, version));
    }
}
