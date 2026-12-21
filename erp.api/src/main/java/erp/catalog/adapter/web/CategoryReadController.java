package erp.catalog.adapter.web;

import erp.catalog.application.Categories;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
@Tag(name = "catalog")
class CategoryReadController {

    private final Categories categories;

    CategoryReadController(Categories categories) {
        this.categories = categories;
    }

    @GetMapping
    @RequirePermission(Permission.CATALOG_READ)
    @Operation(
            summary = "List categories",
            description = "All of them at once, sorted by name, also the inactive ones.")
    List<CategoryResponse> listCategories() {
        return categories.list().stream().map(CategoryResponse::of).toList();
    }
}
