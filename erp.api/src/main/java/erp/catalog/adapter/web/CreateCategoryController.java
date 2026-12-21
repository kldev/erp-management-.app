package erp.catalog.adapter.web;

import erp.catalog.application.CreateCategory;
import erp.catalog.domain.Category;
import erp.shared.adapter.web.Changes.CreatedResponse;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
@Tag(name = "catalog")
class CreateCategoryController {

    record CreateCategoryRequest(
            @Schema(description = "Unique regardless of case", maxLength = Category.MAX_NAME)
                    String name) {}

    private final CreateCategory createCategory;

    CreateCategoryController(CreateCategory createCategory) {
        this.createCategory = createCategory;
    }

    @PostMapping
    @RequirePermission(Permission.CATALOG_MANAGE)
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @Operation(summary = "Create a category")
    ResponseEntity<CreatedResponse> createCategory(@RequestBody CreateCategoryRequest request) {
        // No Location, because a category has no address of its own: the list contains everything.
        return Problems.respond(
                createCategory.handle(request.name()),
                id -> ResponseEntity.status(HttpStatus.CREATED).body(new CreatedResponse(id, 1)));
    }
}
