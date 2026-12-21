package erp.catalog.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.catalog.application.ChangeProduct;
import erp.catalog.domain.ProductDetails;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.MoneyBody;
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
@RequestMapping("/api/products")
@Tag(name = "catalog")
class ProductDetailsController {

    record ChangeProductRequest(
            @Schema(description = Changes.VERSION) Long version,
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
            @Schema(description = "An active category, or the one the product already has")
                    UUID categoryId,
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

    private final ChangeProduct changeProduct;

    ProductDetailsController(ChangeProduct changeProduct) {
        this.changeProduct = changeProduct;
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.CATALOG_MANAGE)
    @Operation(summary = "Change all data of a product")
    ResponseEntity<VersionResponse> changeProduct(
            @Parameter(description = "Product to change") @PathVariable UUID id,
            @RequestBody ChangeProductRequest request) {
        return version(changeProduct.handle(id, request.version(), request.toInput()));
    }
}
