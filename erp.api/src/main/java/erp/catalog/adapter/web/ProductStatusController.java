package erp.catalog.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.catalog.application.ChangeProductStatus;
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
@RequestMapping("/api/products")
@Tag(name = "catalog")
class ProductStatusController {

    private final ChangeProductStatus changeProductStatus;

    ProductStatusController(ChangeProductStatus changeProductStatus) {
        this.changeProductStatus = changeProductStatus;
    }

    @PostMapping("/{id}/deactivate")
    @RequirePermission(Permission.CATALOG_MANAGE)
    @Operation(
            summary = "Deactivate a product",
            description = "It cannot be added to new documents. The existing ones do not change.")
    ResponseEntity<VersionResponse> deactivateProduct(
            @Parameter(description = "Product to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(changeProductStatus.deactivate(id, request.version()));
    }

    @PostMapping("/{id}/activate")
    @RequirePermission(Permission.CATALOG_MANAGE)
    @Operation(
            summary = "Activate a product",
            description = "Possible also in an inactive category.")
    ResponseEntity<VersionResponse> activateProduct(
            @Parameter(description = "Product to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(changeProductStatus.activate(id, request.version()));
    }
}
