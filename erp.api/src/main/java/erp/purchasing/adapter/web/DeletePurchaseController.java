package erp.purchasing.adapter.web;

import erp.purchasing.application.DeletePurchaseOrder;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/purchases")
@Tag(name = "purchases")
class DeletePurchaseController {

    private final DeletePurchaseOrder deletePurchaseOrder;

    DeletePurchaseController(DeletePurchaseOrder deletePurchaseOrder) {
        this.deletePurchaseOrder = deletePurchaseOrder;
    }

    @DeleteMapping("/{id}")
    @RequirePermission(Permission.PURCHASES_MANAGE)
    @ApiResponse(responseCode = "204", useReturnTypeSchema = true)
    @Operation(
            summary = "Delete a draft",
            description = "Its number is not used again. A submitted purchase is cancelled.")
    ResponseEntity<Void> deletePurchase(
            @Parameter(description = "Draft to delete") @PathVariable UUID id,
            @Parameter(description = Changes.VERSION) @RequestParam long version) {
        return Problems.respond(
                deletePurchaseOrder.handle(id, version), _ -> ResponseEntity.noContent().build());
    }
}
