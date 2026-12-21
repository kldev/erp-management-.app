package erp.catalog.adapter.web;

import erp.catalog.application.CreateProduct;
import erp.catalog.domain.ProductDetails;
import erp.shared.adapter.web.Changes.CreatedResponse;
import erp.shared.adapter.web.MoneyBody;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
@Tag(name = "catalog")
class CreateProductController {

    record CreateProductRequest(
            @Schema(
                            description =
                                    "Letters without accents, digits and - _ . / without spaces, unique regardless of case",
                            maxLength = ProductDetails.MAX_SKU)
                    String sku,
            @Schema(description = "Name shown on documents", maxLength = ProductDetails.MAX_NAME)
                    String name,
            @Schema(
                            description = "For employees, may be empty and have many lines",
                            maxLength = ProductDetails.MAX_DESCRIPTION)
                    String description,
            @Schema(description = "An active category") UUID categoryId,
            @Schema(description = "Net selling price of one piece, in PLN") MoneyBody price,
            @Schema(description = "Approximate net purchase cost of one piece, in PLN")
                    MoneyBody cost,
            @Schema(description = "Kind of the VAT rate, not the rate itself") String vatCategory,
            @Schema(
                            description = "Stock at or below it is low. Zero turns the warning off",
                            minimum = "0",
                            maximum = "" + ProductDetails.MAX_THRESHOLD)
                    Integer lowStockThreshold) {

        ProductDetails.Input toInput() {
            return new ProductDetails.Input(
                    sku,
                    name,
                    description,
                    categoryId,
                    MoneyBody.toInput(price),
                    MoneyBody.toInput(cost),
                    vatCategory,
                    lowStockThreshold);
        }
    }

    private final CreateProduct createProduct;

    CreateProductController(CreateProduct createProduct) {
        this.createProduct = createProduct;
    }

    @PostMapping
    @RequirePermission(Permission.CATALOG_MANAGE)
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @Operation(summary = "Create a product")
    ResponseEntity<CreatedResponse> createProduct(@RequestBody CreateProductRequest request) {
        return Problems.respond(
                createProduct.handle(request.toInput()),
                id ->
                        ResponseEntity.created(URI.create("/api/products/" + id))
                                .body(new CreatedResponse(id, 1)));
    }
}
