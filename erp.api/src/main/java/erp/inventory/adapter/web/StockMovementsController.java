package erp.inventory.adapter.web;

import erp.inventory.DocumentStock.Document;
import erp.inventory.application.Stock;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.application.Chunk;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Permission;
import erp.shared.domain.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stock")
@Tag(name = "inventory")
class StockMovementsController {

    record StockMovementResponse(
            @Schema(description = "Identifier") UUID id,
            @Schema(description = "Kind of the movement") String type,
            @Schema(description = "Difference in pieces, below zero when goods left") int change,
            @Schema(description = "Stock after the movement") int quantityAfter,
            @Schema(
                            description = "Why the stock was adjusted. Null for the other kinds",
                            nullable = true)
                    String reason,
            @Schema(description = "When it happened") Instant createdAt,
            @Schema(description = "Name of the person who did it") String createdByName,
            @Schema(description = "What moved the goods. Null for an adjustment")
                    MovementDocumentResponse document) {

        static StockMovementResponse of(Stock.Movement movement) {
            return new StockMovementResponse(
                    movement.id(),
                    movement.type().code(),
                    movement.change(),
                    movement.quantityAfter(),
                    movement.reason(),
                    movement.createdAt(),
                    movement.createdByName(),
                    MovementDocumentResponse.of(movement.document()));
        }
    }

    /** Only what anybody who sees the movement may know about the document. */
    record MovementDocumentResponse(
            @Schema(description = "Kind of the document") String type,
            @Schema(description = "Identifier of the document") UUID id,
            @Schema(description = "Number for people") String number) {

        static MovementDocumentResponse of(Document document) {
            return document == null
                    ? null
                    : new MovementDocumentResponse(
                            document.type().code(), document.id(), document.number());
        }
    }

    private final Stock stock;

    StockMovementsController(Stock stock) {
        this.stock = stock;
    }

    @GetMapping("/{productId}/movements")
    @RequirePermission(Permission.CATALOG_READ)
    @Operation(
            summary = "List movements of a product",
            description =
                    "A page from the newest one and the information whether there is another one, without the total.")
    ResponseEntity<Chunk<StockMovementResponse>> listStockMovements(
            @Parameter(description = "Product whose stock was changed") @PathVariable
                    UUID productId,
            @Parameter(description = "Page, counted from 0")
                    @RequestParam(defaultValue = "0")
                    @Min(0)
                    @Max(10_000)
                    int page,
            @Parameter(description = "Movements on a page")
                    @RequestParam(defaultValue = "20")
                    @Min(1)
                    @Max(100)
                    int size) {
        Result<UUID> product =
                stock.hasProduct(productId)
                        ? Result.ok(productId)
                        : Result.refused(GeneralErrors.NOT_FOUND);
        return Problems.respond(
                product,
                id ->
                        ResponseEntity.ok(
                                stock.movements(id, page, size).map(StockMovementResponse::of)));
    }
}
