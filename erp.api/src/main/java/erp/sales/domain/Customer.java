package erp.sales.domain;

import erp.shared.domain.Address;
import erp.shared.domain.Result;
import erp.shared.domain.TaxNumber;
import erp.shared.domain.Versioned;
import java.util.Optional;
import java.util.UUID;

/** Whom the company sells to. Changing a customer never changes documents already sent. */
public record Customer(UUID id, CustomerDetails details, boolean active, long version)
        implements Versioned {

    public static Customer create(UUID id, CustomerDetails details) {
        return new Customer(id, details, true, 1);
    }

    /** Everything may change, also the kind, because it could have been chosen by mistake. */
    public Result<Customer> change(CustomerDetails newDetails) {
        return Result.ok(new Customer(id, newDetails, active, version));
    }

    public Result<Customer> changeIdentity(CustomerIdentity identity) {
        return change(details.withIdentity(identity));
    }

    public Result<Customer> changeEmail(String email) {
        return change(details.withEmail(email));
    }

    public Result<Customer> changePhone(String phone) {
        return change(details.withPhone(phone));
    }

    public Result<Customer> changeAddress(Address address) {
        return change(details.withAddress(address));
    }

    public Result<Customer> activate() {
        return Result.ok(new Customer(id, details, true, version));
    }

    public Result<Customer> deactivate() {
        return Result.ok(new Customer(id, details, false, version));
    }

    /** The number that VIES knows. Empty for a person and for a company without an EU number. */
    public Optional<TaxNumber> foreignVatNumber() {
        return Optional.ofNullable(details.taxNumber())
                .filter(number -> number.country().isInEuAbroad());
    }
}
