package erp.sales.application;

import erp.sales.domain.Customer;
import erp.sales.domain.CustomerDetails;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.Result;
import erp.shared.domain.Uuid7;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class CreateCustomer {

    private final Customers customers;
    private final WriteSession writeSession;

    CreateCustomer(Customers customers, WriteSession writeSession) {
        this.customers = customers;
        this.writeSession = writeSession;
    }

    /** Returns the identifier of the new customer. Its version is 1. */
    public Result<UUID> handle(CustomerDetails.Input input) {
        var checks = new Checks();
        var details = CustomerDetails.check(checks, input);
        if (checks.failed()) {
            return checks.refused();
        }
        var customer = Customer.create(Uuid7.create(), details);
        return Result.ok(
                writeSession.execute(() -> {
                    customers.create(customer);
                    return customer.id();
                }));
    }
}
