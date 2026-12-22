package erp.purchasing.domain;

import erp.shared.domain.Address;
import erp.shared.domain.Result;
import erp.shared.domain.Versioned;
import java.util.UUID;

/** Whom the company buys from. Only an active one may be in a new purchase. */
public record Supplier(UUID id, SupplierDetails details, boolean active, long version)
        implements Versioned {

    public static Supplier create(UUID id, SupplierDetails details) {
        return new Supplier(id, details, true, 1);
    }

    public Result<Supplier> changeIdentity(SupplierIdentity identity) {
        return change(details.withIdentity(identity));
    }

    public Result<Supplier> changeEmail(String email) {
        return change(details.withEmail(email));
    }

    public Result<Supplier> changePhone(String phone) {
        return change(details.withPhone(phone));
    }

    public Result<Supplier> changeAddress(Address address) {
        return change(details.withAddress(address));
    }

    public Result<Supplier> activate() {
        return Result.ok(new Supplier(id, details, true, version));
    }

    public Result<Supplier> deactivate() {
        return Result.ok(new Supplier(id, details, false, version));
    }

    private Result<Supplier> change(SupplierDetails newDetails) {
        return Result.ok(new Supplier(id, newDetails, active, version));
    }
}
