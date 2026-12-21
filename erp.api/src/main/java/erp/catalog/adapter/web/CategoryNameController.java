package erp.catalog.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.catalog.application.RenameCategory;
import erp.catalog.domain.Category;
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
@RequestMapping("/api/categories")
@Tag(name = "catalog")
class CategoryNameController {

    record RenameCategoryRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(description = "Unique regardless of case", maxLength = Category.MAX_NAME)
                    String name) {}

    private final RenameCategory renameCategory;

    CategoryNameController(RenameCategory renameCategory) {
        this.renameCategory = renameCategory;
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.CATALOG_MANAGE)
    @Operation(summary = "Rename a category")
    ResponseEntity<VersionResponse> renameCategory(
            @Parameter(description = "Category to change") @PathVariable UUID id,
            @RequestBody RenameCategoryRequest request) {
        return version(renameCategory.handle(id, request.version(), request.name()));
    }
}
