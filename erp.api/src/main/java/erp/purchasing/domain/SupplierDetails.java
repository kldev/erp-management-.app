package erp.purchasing.domain;

import erp.shared.domain.Address;
import erp.shared.domain.Checks;
import erp.shared.domain.Email;
import erp.shared.domain.Phone;
import erp.shared.domain.TaxNumber;

/**
 * Checked data of a supplier. A new one gives all of them at once, and later each part changes
 * alone. The e-mail and the phone are empty when not given.
 */
public record SupplierDetails(
        SupplierIdentity identity, String email, String phone, Address address) {

    /** As it came in a request. */
    public record Input(
            String name,
            TaxNumber.Input taxNumber,
            String email,
            String phone,
            Address.Input address) {}

    /** The result is valid only when no check failed. */
    public static SupplierDetails check(Checks checks, Input input) {
        return new SupplierDetails(
                SupplierIdentity.check(checks, input.name(), input.taxNumber()),
                checkEmail(checks, input.email()),
                checkPhone(checks, input.phone()),
                checkAddress(checks, input.address()));
    }

    /** An empty text removes the e-mail. */
    public static String checkEmail(Checks checks, String email) {
        return Email.checkOptional(checks, "email", email);
    }

    /** An empty text removes the phone. */
    public static String checkPhone(Checks checks, String phone) {
        return Phone.checkOptional(checks, "phone", phone);
    }

    public static Address checkAddress(Checks checks, Address.Input address) {
        return Address.check(checks, "address", address);
    }

    SupplierDetails withIdentity(SupplierIdentity newIdentity) {
        return new SupplierDetails(newIdentity, email, phone, address);
    }

    SupplierDetails withEmail(String newEmail) {
        return new SupplierDetails(identity, newEmail, phone, address);
    }

    SupplierDetails withPhone(String newPhone) {
        return new SupplierDetails(identity, email, newPhone, address);
    }

    SupplierDetails withAddress(Address newAddress) {
        return new SupplierDetails(identity, email, phone, newAddress);
    }
}
