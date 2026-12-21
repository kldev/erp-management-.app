package erp.catalog.adapter.web;

import erp.catalog.application.Products;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.application.Chunk;
import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Permission;
import erp.shared.domain.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
@Tag(name = "catalog")
class ProductReadController {

    private final Products products;

    ProductReadController(Products products) {
        this.products = products;
    }

    @GetMapping
    @RequirePermission(Permission.CATALOG_READ)
    @Operation(
            summary = "List products",
            description =
                    "A page sorted by name and the information whether there is another one, without the total.")
    ResponseEntity<Chunk<ProductResponse>> listProducts(
            @Parameter(description = "Part of the SKU or name") @RequestParam(required = false)
                    String search,
            @Parameter(description = "Only products of this category")
                    @RequestParam(required = false)
                    UUID categoryId,
            @Parameter(description = "Only active or only inactive products")
                    @RequestParam(required = false)
                    Boolean active,
            @Parameter(description = "Only products with low stock, or only the others")
                    @RequestParam(required = false)
                    Boolean lowStock,
            @Parameter(description = "Page, counted from 0")
                    @RequestParam(defaultValue = "0")
                    @Min(0)
                    @Max(10_000)
                    int page,
            @Parameter(description = "Products on a page")
                    @RequestParam(defaultValue = "20")
                    @Min(1)
                    @Max(100)
                    int size) {
        return Problems.respond(
                filter(search, categoryId, active, lowStock),
                filter ->
                        ResponseEntity.ok(
                                products.list(filter, page, size).map(ProductResponse::of)));
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.CATALOG_READ)
    @Operation(summary = "Get a product")
    ResponseEntity<ProductResponse> getProduct(
            @Parameter(description = "Product to read") @PathVariable UUID id) {
        Result<Products.Shown> found =
                products.show(id)
                        .map(Result::ok)
                        .orElseGet(() -> Result.refused(GeneralErrors.NOT_FOUND));
        return Problems.respond(found, shown -> ResponseEntity.ok(ProductResponse.of(shown)));
    }

    private static Result<Products.Filter> filter(
            String search, UUID categoryId, Boolean active, Boolean lowStock) {
        var checks = new Checks();
        var text = search == null || search.isBlank() ? null : checks.text("search", search, 200);
        return checks.failed()
                ? checks.refused()
                : Result.ok(new Products.Filter(text, categoryId, active, lowStock));
    }
}
