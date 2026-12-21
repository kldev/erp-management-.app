package erp.catalog.adapter.web;

import erp.catalog.application.Products;
import erp.shared.adapter.web.MoneyBody;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

record ProductResponse(
        @Schema(description = "Identifier") UUID id,
        @Schema(description = "Code of the product, unique regardless of case") String sku,
        @Schema(description = "Name shown on documents") String name,
        @Schema(description = "For employees, may be empty and have many lines") String description,
        @Schema(description = "Category of the product") UUID categoryId,
        @Schema(description = "Name of the category") String categoryName,
        @Schema(description = "A product keeps its category also when it becomes inactive")
                boolean categoryActive,
        @Schema(description = "Net selling price of one piece") MoneyBody price,
        @Schema(description = "Approximate net purchase cost of one piece") MoneyBody cost,
        @Schema(description = "Kind of the VAT rate, not the rate itself") String vatCategory,
        @Schema(description = "Stock at or below it is low. Zero turns the warning off")
                int lowStockThreshold,
        @Schema(description = "Pieces that can be sold now") int stock,
        @Schema(description = "The stock is at or below the threshold") boolean lowStock,
        @Schema(description = "Only an active product can be added to a new document")
                boolean active,
        @Schema(description = "Send it back with a change") long version) {

    static ProductResponse of(Products.Shown shown) {
        var product = shown.product();
        var details = product.details();
        return new ProductResponse(
                product.id(),
                details.sku(),
                details.name(),
                details.description(),
                details.categoryId(),
                shown.categoryName(),
                shown.categoryActive(),
                MoneyBody.of(details.price()),
                MoneyBody.of(details.cost()),
                details.vatCategory().code(),
                details.lowStockThreshold(),
                shown.stock(),
                shown.lowStock(),
                product.active(),
                product.version());
    }
}
