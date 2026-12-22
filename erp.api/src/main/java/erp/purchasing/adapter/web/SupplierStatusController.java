package erp.purchasing.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.purchasing.application.ChangeSupplierStatus;
import erp.shared.adapter.web.Changes.VersionRequest;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/suppliers")
@Tag(name = "suppliers")
class SupplierStatusController {

    private final ChangeSupplierStatus changeSupplierStatus;

    SupplierStatusController(ChangeSupplierStatus changeSupplierStatus) {
        this.changeSupplierStatus = changeSupplierStatus;
    }

    @PostMapping("/{id}/deactivate")
    @RequirePermission(Permission.SUPPLIERS_MANAGE)
    @Operation(
            summary = "Deactivate a supplier",
            description = "It cannot be chosen in a new purchase. The submitted ones go on.")
    ResponseEntity<VersionResponse> deactivateSupplier(
            @Parameter(description = "Supplier to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(changeSupplierStatus.deactivate(id, request.version()));
    }

    @PostMapping("/{id}/activate")
    @RequirePermission(Permission.SUPPLIERS_MANAGE)
    @Operation(summary = "Activate a supplier")
    ResponseEntity<VersionResponse> activateSupplier(
            @Parameter(description = "Supplier to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(changeSupplierStatus.activate(id, request.version()));
    }
}
