package erp.sales.domain;

import erp.shared.domain.Address;
import erp.shared.domain.Checks;
import erp.shared.domain.CountryCode;
import erp.shared.domain.GeneralErrors;

/** Where the goods go. When the customer picks them up, it is the address of the warehouse. */
public record Delivery(boolean pickup, Address address) {

    /** The address from the request is not read for a pickup. Valid only when no check failed. */
    static Delivery check(Checks checks, Boolean pickup, Address.Input address, Address warehouse) {
        if (pickup == null) {
            checks.add("pickup", GeneralErrors.REQUIRED);
            return new Delivery(true, warehouse);
        }
        if (pickup) {
            return new Delivery(true, warehouse);
        }
        var checked = Address.check(checks, "deliveryAddress", address);
        if (!checked.country().equals(CountryCode.POLAND)) {
            checks.add("deliveryAddress.country", GeneralErrors.COUNTRY_NOT_SUPPORTED);
        }
        return new Delivery(false, checked);
    }
}
