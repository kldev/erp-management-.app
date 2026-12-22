package erp.sales;

import erp.shared.domain.Address;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.TaxNumber;
import java.util.Optional;
import java.util.UUID;

/** Customers as invoices see them. */
public interface Buyers {

    /** A person has no tax number. Only an active customer may be chosen for a new document. */
    record BuyerData(
            CustomerKind kind, String name, TaxNumber taxNumber, Address address, boolean active) {}

    Optional<BuyerData> find(UUID customerId);
}
