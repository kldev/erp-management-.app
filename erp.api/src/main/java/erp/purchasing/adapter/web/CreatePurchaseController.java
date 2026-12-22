package erp.purchasing.adapter.web;

import erp.purchasing.application.CreatePurchaseOrder;
import erp.purchasing.domain.PurchaseOrderDraft;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/purchases")
@Tag(name = "purchases")
class CreatePurchaseController {

    record CreatePurchaseRequest(
            @Schema(description = "Active supplier") UUID supplierId,
            @Schema(description = "Currency of the whole purchase, also of all costs")
                    String currency,
            @Schema(description = "From 1 to 100 lines") List<PurchaseLineRequest> lines) {}

    record CreatedPurchaseResponse(
            @Schema(description = "Identifier of the purchase") UUID id,
            @Schema(description = "Number for people", example = "PO-2026-00001") String number) {}

    private final CreatePurchaseOrder createPurchaseOrder;

    CreatePurchaseController(CreatePurchaseOrder createPurchaseOrder) {
        this.createPurchaseOrder = createPurchaseOrder;
    }

    @PostMapping
    @RequirePermission(Permission.PURCHASES_MANAGE)
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @Operation(
            summary = "Create a draft of a purchase",
            description =
                    "The person who creates it becomes its author. The same request sent again with the same key gives the same answer and creates nothing.")
    ResponseEntity<CreatedPurchaseResponse> createPurchase(
            // Not required here, so a missing key is reported together with the other errors.
            @Parameter(
                            description =
                                    "Created by the caller, one for each new purchase. Keep it when repeating the request",
                            required = true)
                    @RequestHeader(name = CreatePurchaseOrder.KEY_FIELD, required = false)
                    UUID requestKey,
            @RequestBody CreatePurchaseRequest request) {
        return Problems.respond(
                createPurchaseOrder.handle(
                        requestKey,
                        new PurchaseOrderDraft.Input(
                                request.supplierId(),
                                request.currency(),
                                PurchaseLineRequest.toInput(request.lines()))),
                purchase ->
                        ResponseEntity.created(URI.create("/api/purchases/" + purchase.id()))
                                .body(
                                        new CreatedPurchaseResponse(
                                                purchase.id(), purchase.number())));
    }
}
