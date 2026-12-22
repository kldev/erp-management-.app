package erp.sales.adapter.web;

import erp.sales.application.CreateOrder;
import erp.sales.domain.OrderDraft;
import erp.shared.adapter.web.AddressBody;
import erp.shared.adapter.web.MoneyBody;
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
@RequestMapping("/api/orders")
@Tag(name = "orders")
class CreateOrderController {

    record CreateOrderRequest(
            @Schema(description = "Active customer") UUID customerId,
            @Schema(description = "Currency of the whole order. Prices in EUR are converted")
                    String currency,
            @Schema(description = "The customer takes the goods from the warehouse") Boolean pickup,
            @Schema(
                            description =
                                    "Address in Poland, or for a company in any EU country. Not read for a pickup")
                    AddressBody deliveryAddress,
            @Schema(description = "From 1 to 100 lines") List<OrderLineRequest> lines) {

        OrderDraft.Input toInput() {
            return new OrderDraft.Input(
                    customerId,
                    currency,
                    pickup,
                    AddressBody.toInput(deliveryAddress),
                    OrderLineRequest.toInput(lines));
        }
    }

    record CreatedOrderResponse(
            @Schema(description = "Identifier of the order") UUID id,
            @Schema(description = "Its first version") long version,
            @Schema(description = "Number for people", example = "SO-2026-00001") String number,
            @Schema(description = "Total with the prices taken when the order was saved")
                    MoneyBody netTotal) {}

    private final CreateOrder createOrder;

    CreateOrderController(CreateOrder createOrder) {
        this.createOrder = createOrder;
    }

    @PostMapping
    @RequirePermission(Permission.ORDERS_MANAGE)
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @Operation(
            summary = "Create an order",
            description =
                    "Takes the goods from stock at once, all of them or none. The same request sent again with the same key gives the same answer and creates nothing.")
    ResponseEntity<CreatedOrderResponse> createOrder(
            // Not required here, so a missing key is reported together with the other errors.
            @Parameter(
                            description =
                                    "Created by the caller, one for each new order. Keep it when repeating the request",
                            required = true)
                    @RequestHeader(name = CreateOrder.KEY_FIELD, required = false)
                    UUID requestKey,
            @RequestBody CreateOrderRequest request) {
        return Problems.respond(
                createOrder.handle(requestKey, request.toInput()),
                order ->
                        ResponseEntity.created(URI.create("/api/orders/" + order.id()))
                                .body(
                                        new CreatedOrderResponse(
                                                order.id(),
                                                1,
                                                order.number(),
                                                MoneyBody.of(order.netTotal()))));
    }
}
