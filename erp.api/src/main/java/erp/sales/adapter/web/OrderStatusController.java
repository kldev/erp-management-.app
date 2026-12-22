package erp.sales.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.sales.application.CancelOrder;
import erp.sales.application.DeliverOrder;
import erp.sales.application.ShipOrder;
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
@RequestMapping("/api/orders")
@Tag(name = "orders")
class OrderStatusController {

    private final ShipOrder shipOrder;
    private final DeliverOrder deliverOrder;
    private final CancelOrder cancelOrder;

    OrderStatusController(ShipOrder shipOrder, DeliverOrder deliverOrder, CancelOrder cancelOrder) {
        this.shipOrder = shipOrder;
        this.deliverOrder = deliverOrder;
        this.cancelOrder = cancelOrder;
    }

    @PostMapping("/{id}/ship")
    @RequirePermission(Permission.ORDERS_MANAGE)
    @Operation(
            summary = "Mark an order as shipped",
            description = "Only a pending one. It cannot be cancelled any more.")
    ResponseEntity<VersionResponse> shipOrder(
            @Parameter(description = "Order to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(shipOrder.handle(id, request.version()));
    }

    @PostMapping("/{id}/deliver")
    @RequirePermission(Permission.ORDERS_MANAGE)
    @Operation(summary = "Mark an order as delivered", description = "Only a shipped one.")
    ResponseEntity<VersionResponse> deliverOrder(
            @Parameter(description = "Order to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(deliverOrder.handle(id, request.version()));
    }

    @PostMapping("/{id}/cancel")
    @RequirePermission(Permission.ORDERS_MANAGE)
    @Operation(
            summary = "Cancel an order",
            description =
                    "Only a pending one without an active invoice. All its goods go back to the stock.")
    ResponseEntity<VersionResponse> cancelOrder(
            @Parameter(description = "Order to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(cancelOrder.handle(id, request.version()));
    }
}
