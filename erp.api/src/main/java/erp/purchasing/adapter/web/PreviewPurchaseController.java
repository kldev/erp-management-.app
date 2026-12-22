package erp.purchasing.adapter.web;

import erp.purchasing.application.PreviewPurchaseOrder;
import erp.shared.adapter.web.MoneyBody;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/purchases")
@Tag(name = "purchases")
class PreviewPurchaseController {

    record PreviewPurchaseRequest(
            @Schema(description = "Currency of the whole purchase, also of all costs")
                    String currency,
            @Schema(description = "From 1 to 100 lines") List<PurchaseLineRequest> lines) {}

    record PreviewPurchaseLineResponse(
            @Schema(description = "Product") UUID productId,
            @Schema(description = "Net amount of the line") MoneyBody net,
            @Schema(description = "Only an active product can be bought") boolean active) {

        static PreviewPurchaseLineResponse of(PreviewPurchaseOrder.Line preview) {
            return new PreviewPurchaseLineResponse(
                    preview.line().productId(),
                    MoneyBody.of(preview.line().net()),
                    preview.active());
        }
    }

    record PreviewPurchaseResponse(
            @Schema(description = "Lines in the same order as in the request")
                    List<PreviewPurchaseLineResponse> lines,
            @Schema(description = "Sum of the lines") MoneyBody netTotal,
            @Schema(
                            description =
                                    "The amount is so large that its author may not approve it. Null when there is no exchange rate for today",
                            nullable = true)
                    Boolean needsAnotherApprover) {}

    private final PreviewPurchaseOrder previewPurchaseOrder;

    PreviewPurchaseController(PreviewPurchaseOrder previewPurchaseOrder) {
        this.previewPurchaseOrder = previewPurchaseOrder;
    }

    @PostMapping("/preview")
    @RequirePermission(Permission.PURCHASES_MANAGE)
    @Operation(summary = "Count a purchase without saving it")
    ResponseEntity<PreviewPurchaseResponse> previewPurchase(
            @RequestBody PreviewPurchaseRequest request) {
        return Problems.respond(
                previewPurchaseOrder.handle(
                        request.currency(), PurchaseLineRequest.toInput(request.lines())),
                preview ->
                        ResponseEntity.ok(
                                new PreviewPurchaseResponse(
                                        preview.lines().stream()
                                                .map(PreviewPurchaseLineResponse::of)
                                                .toList(),
                                        MoneyBody.of(preview.netTotal()),
                                        preview.needsAnotherApprover())));
    }
}
