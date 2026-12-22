package erp.sales.domain;

import erp.shared.domain.Address;
import erp.shared.domain.Checks;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.Email;
import erp.shared.domain.Phone;
import erp.shared.domain.TaxNumber;

/** Checked data of a customer. The tax number is null for a person and only for a person. */
public record CustomerDetails(
        CustomerKind kind,
        String name,
        TaxNumber taxNumber,
        String email,
        String phone,
        Address address) {

    /** As it came in a request. */
    public record Input(
            String kind,
            String name,
            TaxNumber.Input taxNumber,
            String email,
            String phone,
            Address.Input address) {}

    /** The result is valid only when no check failed. */
    public static CustomerDetails check(Checks checks, Input input) {
        var identity =
                CustomerIdentity.check(checks, input.kind(), input.name(), input.taxNumber());
        return new CustomerDetails(
                identity.kind(),
                identity.name(),
                identity.taxNumber(),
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

    CustomerDetails withIdentity(CustomerIdentity identity) {
        return new CustomerDetails(
                identity.kind(), identity.name(), identity.taxNumber(), email, phone, address);
    }

    CustomerDetails withEmail(String newEmail) {
        return new CustomerDetails(kind, name, taxNumber, newEmail, phone, address);
    }

    CustomerDetails withPhone(String newPhone) {
        return new CustomerDetails(kind, name, taxNumber, email, newPhone, address);
    }

    CustomerDetails withAddress(Address newAddress) {
        return new CustomerDetails(kind, name, taxNumber, email, phone, newAddress);
    }
}
