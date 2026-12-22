package erp.sales.adapter.web;

import erp.sales.application.PreviewOrder;
import erp.shared.adapter.web.ExchangeRateBody;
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
@RequestMapping("/api/orders")
@Tag(name = "orders")
class PreviewOrderController {

    record PreviewOrderRequest(
            @Schema(description = "Currency of the whole order") String currency,
            @Schema(description = "From 1 to 100 lines") List<OrderLineRequest> lines) {}

    record PreviewLineResponse(
            @Schema(description = "Product") UUID productId,
            @Schema(description = "Code of the product") String sku,
            @Schema(description = "Name of the product") String productName,
            @Schema(description = "Net price of one piece before the discount") MoneyBody unitPrice,
            @Schema(description = "Net amount of the line after the discount") MoneyBody net,
            @Schema(description = "Pieces in stock now") int stock,
            @Schema(description = "Only an active product can be ordered") boolean active) {

        static PreviewLineResponse of(PreviewOrder.Line preview) {
            var line = preview.line();
            return new PreviewLineResponse(
                    line.productId(),
                    line.sku(),
                    line.productName(),
                    MoneyBody.of(line.unitPrice()),
                    MoneyBody.of(line.net()),
                    preview.stock(),
                    preview.active());
        }
    }

    record PreviewOrderResponse(
            @Schema(description = "Lines in the same order as in the request")
                    List<PreviewLineResponse> lines,
            @Schema(description = "Sum of the lines") MoneyBody netTotal,
            @Schema(description = "Rate of the prices. Null in PLN")
                    ExchangeRateBody exchangeRate) {}

    private final PreviewOrder previewOrder;

    PreviewOrderController(PreviewOrder previewOrder) {
        this.previewOrder = previewOrder;
    }

    @PostMapping("/preview")
    @RequirePermission(Permission.ORDERS_MANAGE)
    @Operation(
            summary = "Count an order without saving it",
            description =
                    "Prices, the total and the stock at this moment. An order saved later takes the prices of that later moment.")
    ResponseEntity<PreviewOrderResponse> previewOrder(@RequestBody PreviewOrderRequest request) {
        return Problems.respond(
                previewOrder.handle(request.currency(), OrderLineRequest.toInput(request.lines())),
                preview ->
                        ResponseEntity.ok(
                                new PreviewOrderResponse(
                                        preview.lines().stream()
                                                .map(PreviewLineResponse::of)
                                                .toList(),
                                        MoneyBody.of(preview.netTotal()),
                                        ExchangeRateBody.of(preview.exchangeRate()))));
    }
}
