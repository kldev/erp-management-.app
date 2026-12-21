package erp.inventory.adapter.web;

import erp.inventory.application.AdjustStock;
import erp.inventory.domain.StockAdjustment;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stock")
@Tag(name = "inventory")
class StockAdjustmentController {

    record AdjustStockRequest(
            @Schema(
                            description =
                                    "Difference in pieces, below zero when they are missing, never zero",
                            minimum = "-" + StockAdjustment.MAX_CHANGE,
                            maximum = "" + StockAdjustment.MAX_CHANGE)
                    Integer change,
            @Schema(
                            description = "Why the stock is different, in one line",
                            maxLength = StockAdjustment.MAX_REASON)
                    String reason) {}

    record StockAdjustedResponse(@Schema(description = "Identifier of the movement") UUID id) {}

    private final AdjustStock adjustStock;

    StockAdjustmentController(AdjustStock adjustStock) {
        this.adjustStock = adjustStock;
    }

    @PostMapping("/{productId}/adjustments")
    @RequirePermission(Permission.STOCK_ADJUST)
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @Operation(
            summary = "Adjust the stock of a product",
            description = "Sent twice, it changes the stock twice.")
    ResponseEntity<StockAdjustedResponse> adjustStock(
            @Parameter(description = "Product to adjust, also an inactive one") @PathVariable
                    UUID productId,
            @RequestBody AdjustStockRequest request) {
        return Problems.respond(
                adjustStock.handle(productId, request.change(), request.reason()),
                id ->
                        ResponseEntity.status(HttpStatus.CREATED)
                                .body(new StockAdjustedResponse(id)));
    }
}
