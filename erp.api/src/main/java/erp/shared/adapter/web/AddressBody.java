package erp.shared.adapter.web;

import erp.shared.domain.Address;
import io.swagger.v3.oas.annotations.media.Schema;

/** An address in requests and responses. */
public record AddressBody(
        @Schema(
                        description = "Street with the number of the building",
                        maxLength = Address.MAX_STREET)
                String street,
        @Schema(
                        description = "In Poland two digits, a dash and three digits",
                        maxLength = Address.MAX_POSTAL_CODE,
                        example = "30-001")
                String postalCode,
        @Schema(description = "City", maxLength = Address.MAX_CITY) String city,
        @Schema(description = "Country of the address") String country) {

    public static AddressBody of(Address address) {
        return new AddressBody(
                address.street(), address.postalCode(), address.city(), address.country().value());
    }

    /** The whole object may be missing in a request. */
    public static Address.Input toInput(AddressBody body) {
        return body == null
                ? null
                : new Address.Input(body.street(), body.postalCode(), body.city(), body.country());
    }
}
