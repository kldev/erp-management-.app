package erp.catalog.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.catalog.application.ChangeCategoryStatus;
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
@RequestMapping("/api/categories")
@Tag(name = "catalog")
class CategoryStatusController {

    private final ChangeCategoryStatus changeCategoryStatus;

    CategoryStatusController(ChangeCategoryStatus changeCategoryStatus) {
        this.changeCategoryStatus = changeCategoryStatus;
    }

    @PostMapping("/{id}/deactivate")
    @RequirePermission(Permission.CATALOG_MANAGE)
    @Operation(
            summary = "Deactivate a category",
            description = "It cannot be given to a product any more. Its products do not change.")
    ResponseEntity<VersionResponse> deactivateCategory(
            @Parameter(description = "Category to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(changeCategoryStatus.deactivate(id, request.version()));
    }

    @PostMapping("/{id}/activate")
    @RequirePermission(Permission.CATALOG_MANAGE)
    @Operation(summary = "Activate a category")
    ResponseEntity<VersionResponse> activateCategory(
            @Parameter(description = "Category to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(changeCategoryStatus.activate(id, request.version()));
    }
}
