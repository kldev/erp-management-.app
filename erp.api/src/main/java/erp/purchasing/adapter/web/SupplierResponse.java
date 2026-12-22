package erp.purchasing.adapter.web;

import erp.purchasing.domain.Supplier;
import erp.shared.adapter.web.AddressBody;
import erp.shared.adapter.web.TaxNumberBody;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

record SupplierResponse(
        @Schema(description = "Identifier") UUID id,
        @Schema(description = "Name of the company") String name,
        @Schema(description = "Saved without separators and the prefix") TaxNumberBody taxNumber,
        @Schema(description = "May be empty") String email,
        @Schema(description = "May be empty") String phone,
        @Schema(description = "Address of the company") AddressBody address,
        @Schema(description = "Only an active supplier can be chosen in a new purchase")
                boolean active,
        @Schema(description = "Send it back with a change") long version) {

    static SupplierResponse of(Supplier supplier) {
        var details = supplier.details();
        return new SupplierResponse(
                supplier.id(),
                details.identity().name(),
                TaxNumberBody.of(details.identity().taxNumber()),
                details.email(),
                details.phone(),
                AddressBody.of(details.address()),
                supplier.active(),
                supplier.version());
    }
}
