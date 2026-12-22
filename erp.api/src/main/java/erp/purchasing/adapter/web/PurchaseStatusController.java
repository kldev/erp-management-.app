package erp.purchasing.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.purchasing.application.ApprovePurchaseOrder;
import erp.purchasing.application.CancelPurchaseOrder;
import erp.purchasing.application.ReceivePurchaseOrder;
import erp.purchasing.application.SubmitPurchaseOrder;
import erp.shared.adapter.web.Changes.VersionRequest;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/purchases")
@Tag(name = "purchases")
class PurchaseStatusController {

    private final SubmitPurchaseOrder submitPurchaseOrder;
    private final ApprovePurchaseOrder approvePurchaseOrder;
    private final ReceivePurchaseOrder receivePurchaseOrder;
    private final CancelPurchaseOrder cancelPurchaseOrder;

    PurchaseStatusController(
            SubmitPurchaseOrder submitPurchaseOrder,
            ApprovePurchaseOrder approvePurchaseOrder,
            ReceivePurchaseOrder receivePurchaseOrder,
            CancelPurchaseOrder cancelPurchaseOrder) {
        this.submitPurchaseOrder = submitPurchaseOrder;
        this.approvePurchaseOrder = approvePurchaseOrder;
        this.receivePurchaseOrder = receivePurchaseOrder;
        this.cancelPurchaseOrder = cancelPurchaseOrder;
    }

    @PostMapping("/{id}/submit")
    @RequirePermission(Permission.PURCHASES_MANAGE)
    @Operation(
            summary = "Submit a draft for approval",
            description =
                    "The content cannot change any more. The supplier and the products have to be active.")
    ResponseEntity<VersionResponse> submitPurchase(
            @Parameter(description = "Purchase to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(submitPurchaseOrder.handle(id, request.version()));
    }

    @PostMapping("/{id}/approve")
    @RequirePermission(Permission.PURCHASES_APPROVE)
    @Operation(
            summary = "Approve a submitted purchase",
            description =
                    "A large one has to be approved by somebody else than its author, whatever their role.")
    ResponseEntity<VersionResponse> approvePurchase(
            @Parameter(description = "Purchase to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(approvePurchaseOrder.handle(id, request.version()));
    }

    @PostMapping("/{id}/receive")
    @RequirePermission(Permission.PURCHASES_RECEIVE)
    @Operation(
            summary = "Receive the goods of an approved purchase",
            description = "Always all of them. They are added to the stock at once.")
    ResponseEntity<VersionResponse> receivePurchase(
            @Parameter(description = "Purchase to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(receivePurchaseOrder.handle(id, request.version()));
    }

    @PostMapping("/{id}/cancel")
    @RequirePermission(Permission.PURCHASES_MANAGE)
    @Operation(summary = "Cancel a purchase", description = "Any that has not been received.")
    ResponseEntity<VersionResponse> cancelPurchase(
            @Parameter(description = "Purchase to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(cancelPurchaseOrder.handle(id, request.version()));
    }
}
