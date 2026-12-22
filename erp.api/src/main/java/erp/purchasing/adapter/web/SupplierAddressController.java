package erp.purchasing.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.purchasing.application.ChangeSupplierAddress;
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
@RequestMapping("/api/suppliers")
@Tag(name = "suppliers")
class SupplierAddressController {

    record ChangeSupplierAddressRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(description = "Address of the company") AddressBody address) {}

    private final ChangeSupplierAddress changeSupplierAddress;

    SupplierAddressController(ChangeSupplierAddress changeSupplierAddress) {
        this.changeSupplierAddress = changeSupplierAddress;
    }

    @PutMapping("/{id}/address")
    @RequirePermission(Permission.SUPPLIERS_MANAGE)
    @Operation(summary = "Change the address of a supplier")
    ResponseEntity<VersionResponse> changeSupplierAddress(
            @Parameter(description = "Supplier to change") @PathVariable UUID id,
            @RequestBody ChangeSupplierAddressRequest request) {
        return version(
                changeSupplierAddress.handle(
                        id, request.version(), AddressBody.toInput(request.address())));
    }
}
