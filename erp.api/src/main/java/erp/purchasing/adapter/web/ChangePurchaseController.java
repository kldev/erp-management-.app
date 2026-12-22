package erp.purchasing.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.purchasing.application.ChangePurchaseOrder;
import erp.purchasing.domain.PurchaseOrderDraft;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/purchases")
@Tag(name = "purchases")
class ChangePurchaseController {

    record ChangePurchaseRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(description = "Active supplier") UUID supplierId,
            @Schema(description = "Currency of the whole purchase, also of all costs")
                    String currency,
            @Schema(description = "From 1 to 100 lines, instead of all the current ones")
                    List<PurchaseLineRequest> lines) {

        PurchaseOrderDraft.Input toInput() {
            return new PurchaseOrderDraft.Input(
                    supplierId, currency, PurchaseLineRequest.toInput(lines));
        }
    }

    private final ChangePurchaseOrder changePurchaseOrder;

    ChangePurchaseController(ChangePurchaseOrder changePurchaseOrder) {
        this.changePurchaseOrder = changePurchaseOrder;
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.PURCHASES_MANAGE)
    @Operation(
            summary = "Change the content of a draft",
            description =
                    "The person who changes it becomes its author. The same content changes nothing.")
    ResponseEntity<VersionResponse> changePurchase(
            @Parameter(description = "Draft to change") @PathVariable UUID id,
            @RequestBody ChangePurchaseRequest request) {
        return version(changePurchaseOrder.handle(id, request.version(), request.toInput()));
    }
}
