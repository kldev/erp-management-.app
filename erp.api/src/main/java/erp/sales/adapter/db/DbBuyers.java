package erp.sales.adapter.db;

import erp.sales.Buyers;
import erp.sales.application.Customers;
import erp.sales.domain.Customer;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class DbBuyers implements Buyers {

    private final Customers customers;

    DbBuyers(Customers customers) {
        this.customers = customers;
    }

    @Override
    public Optional<BuyerData> find(UUID customerId) {
        return customers.find(customerId).map(DbBuyers::toBuyer);
    }

    private static BuyerData toBuyer(Customer customer) {
        var details = customer.details();
        return new BuyerData(
                details.kind(),
                details.name(),
                details.taxNumber(),
                details.address(),
                customer.active());
    }
}
