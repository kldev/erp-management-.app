package erp.reports.adapter.web;

import erp.reports.application.Reports;
import erp.reports.domain.StockValue;
import erp.shared.adapter.web.MoneyBody;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
@Tag(name = "reports")
class StockValueController {

    record StockValueResponse(
            @Schema(description = "Categories with goods in stock, from the most valuable one")
                    List<CategoryValueResponse> categories,
            @Schema(description = "Products in stock") long products,
            @Schema(description = "Pieces in stock") long pieces,
            @Schema(description = "Value of all the goods in PLN") MoneyBody value) {

        static StockValueResponse of(StockValue stock) {
            return new StockValueResponse(
                    stock.categories().stream().map(CategoryValueResponse::of).toList(),
                    stock.products(),
                    stock.pieces(),
                    MoneyBody.of(stock.value()));
        }
    }

    record CategoryValueResponse(
            @Schema(description = "Identifier of the category") UUID id,
            @Schema(description = "Name of the category") String name,
            @Schema(description = "Products in stock") long products,
            @Schema(description = "Pieces in stock") long pieces,
            @Schema(description = "Value in PLN") MoneyBody value) {

        static CategoryValueResponse of(StockValue.Category category) {
            return new CategoryValueResponse(
                    category.id(),
                    category.name(),
                    category.products(),
                    category.pieces(),
                    MoneyBody.of(category.value()));
        }
    }

    private final Reports reports;

    StockValueController(Reports reports) {
        this.reports = reports;
    }

    @GetMapping("/stock-value")
    @RequirePermission(Permission.REPORTS_READ)
    @Operation(
            summary = "Show the value of the stock",
            description =
                    "An estimate: the current stock at the current cost from the catalog, also of inactive products.")
    StockValueResponse showStockValue() {
        return StockValueResponse.of(reports.stockValue());
    }
}
