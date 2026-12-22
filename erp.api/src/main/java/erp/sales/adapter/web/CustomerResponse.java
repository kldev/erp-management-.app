package erp.sales.adapter.web;

import erp.sales.domain.Customer;
import erp.shared.adapter.web.AddressBody;
import erp.shared.adapter.web.TaxNumberBody;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

record CustomerResponse(
        @Schema(description = "Identifier") UUID id,
        @Schema(description = "A company or a private person") String kind,
        @Schema(description = "Name of the company, or the first and last name") String name,
        @Schema(description = "Null for a person") TaxNumberBody taxNumber,
        @Schema(description = "May be empty") String email,
        @Schema(description = "May be empty") String phone,
        @Schema(description = "Address for the invoice") AddressBody address,
        @Schema(description = "Only an active customer can be chosen in a new order or invoice")
                boolean active,
        @Schema(description = "Send it back with a change") long version) {

    static CustomerResponse of(Customer customer) {
        var details = customer.details();
        return new CustomerResponse(
                customer.id(),
                details.kind().code(),
                details.name(),
                TaxNumberBody.of(details.taxNumber()),
                details.email(),
                details.phone(),
                AddressBody.of(details.address()),
                customer.active(),
                customer.version());
    }
}
