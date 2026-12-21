package erp.sales.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.sales.application.ChangeCustomerAddress;
import erp.shared.adapter.web.AddressBody;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
@Tag(name = "customers")
class CustomerAddressController {

    record ChangeCustomerAddressRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(description = "Address for the invoice") AddressBody address) {}

    private final ChangeCustomerAddress changeCustomerAddress;

    CustomerAddressController(ChangeCustomerAddress changeCustomerAddress) {
        this.changeCustomerAddress = changeCustomerAddress;
    }

    @PutMapping("/{id}/address")
    @RequirePermission(Permission.CUSTOMERS_MANAGE)
    @Operation(
            summary = "Change the address of a customer",
            description = "Documents already sent keep the old one.")
    ResponseEntity<VersionResponse> changeCustomerAddress(
            @Parameter(description = "Customer to change") @PathVariable UUID id,
            @RequestBody ChangeCustomerAddressRequest request) {
        return version(
                changeCustomerAddress.handle(
                        id, request.version(), AddressBody.toInput(request.address())));
    }
}
