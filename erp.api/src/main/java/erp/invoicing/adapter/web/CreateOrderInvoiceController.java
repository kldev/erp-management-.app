package erp.invoicing.adapter.web;

import erp.invoicing.application.CreateOrderInvoice;
import erp.shared.adapter.web.Changes.CreatedResponse;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/invoices")
@Tag(name = "invoices")
class CreateOrderInvoiceController {

    record CreateOrderInvoiceRequest(
            @Schema(description = "Order that is not cancelled and has no active invoice")
                    UUID orderId,
            @Schema(description = "Last day to pay") LocalDate dueDate) {}

    private final CreateOrderInvoice createOrderInvoice;

    CreateOrderInvoiceController(CreateOrderInvoice createOrderInvoice) {
        this.createOrderInvoice = createOrderInvoice;
    }

    @PostMapping("/from-order")
    @RequirePermission(Permission.INVOICES_MANAGE)
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @Operation(
            summary = "Create a draft for an order",
            description = "Takes all lines of the order with their prices and discounts.")
    ResponseEntity<CreatedResponse> createOrderInvoice(
            @RequestBody CreateOrderInvoiceRequest request) {
        return Problems.respond(
                createOrderInvoice.handle(request.orderId(), request.dueDate()),
                id ->
                        ResponseEntity.created(URI.create("/api/invoices/" + id))
                                .body(new CreatedResponse(id, 1)));
    }
}
