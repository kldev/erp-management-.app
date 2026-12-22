package erp.sales.domain;

import erp.shared.domain.Address;
import erp.shared.domain.Checks;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.GeneralErrors;

/** Where the goods go. When the customer picks them up, it is the address of the warehouse. */
public record Delivery(boolean pickup, Address address) {

    private static final String COUNTRY_FIELD = "deliveryAddress.country";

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
        if (!checked.country().isInEu()) {
            checks.add(COUNTRY_FIELD, GeneralErrors.COUNTRY_NOT_SUPPORTED);
        }
        return new Delivery(false, checked);
    }

    /** Only companies get goods in another EU country, because a person needs other VAT rules. */
    public void checkCustomer(Checks checks, CustomerKind kind) {
        if (kind == CustomerKind.PERSON && address.country().isInEuAbroad()) {
            checks.add(COUNTRY_FIELD, GeneralErrors.COUNTRY_NOT_SUPPORTED);
        }
    }
}
