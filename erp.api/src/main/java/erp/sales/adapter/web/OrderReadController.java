package erp.sales.adapter.web;

import erp.sales.application.Orders;
import erp.sales.domain.OrderLine;
import erp.sales.domain.OrderStatus;
import erp.shared.adapter.web.AddressBody;
import erp.shared.adapter.web.ExchangeRateBody;
import erp.shared.adapter.web.MoneyBody;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.application.Chunk;
import erp.shared.domain.Checks;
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
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "orders")
class OrderReadController {

    record OrderSummaryResponse(
            @Schema(description = "Identifier") UUID id,
            @Schema(description = "Number for people", example = "SO-2026-00001") String number,
            @Schema(description = "When the order was created") Instant createdAt,
            @Schema(description = "Customer") UUID customerId,
            @Schema(description = "Current name of the customer") String customerName,
            @Schema(description = "Where the order is on its way") String status,
            @Schema(description = "Sum of the lines") MoneyBody netTotal) {

        static OrderSummaryResponse of(Orders.Summary order) {
            return new OrderSummaryResponse(
                    order.id(),
                    order.number(),
                    order.createdAt(),
                    order.customerId(),
                    order.customerName(),
                    order.status().code(),
                    MoneyBody.of(order.netTotal()));
        }
    }

    record OrderLineResponse(
            @Schema(description = "Product") UUID productId,
            @Schema(description = "Code of the product when it was ordered") String sku,
            @Schema(description = "Name of the product when it was ordered") String productName,
            @Schema(description = "Kind of the VAT rate when it was ordered") String vatCategory,
            @Schema(description = "Whole pieces") int quantity,
            @Schema(description = "Net price of one piece before the discount") MoneyBody unitPrice,
            @Schema(description = "Percent with two decimal places", example = "10.00")
                    String discount,
            @Schema(description = "Net amount of the line after the discount") MoneyBody net) {

        static OrderLineResponse of(OrderLine line) {
            return new OrderLineResponse(
                    line.productId(),
                    line.sku(),
                    line.productName(),
                    line.vatCategory().code(),
                    line.quantity(),
                    MoneyBody.of(line.unitPrice()),
                    line.discount().percent().toPlainString(),
                    MoneyBody.of(line.net()));
        }
    }

    record OrderInvoiceResponse(
            @Schema(description = "Identifier of the invoice") UUID id,
            @Schema(description = "Null for a draft", example = "INV-2026-00001", nullable = true)
                    String number,
            @Schema(description = "Where the invoice is on its way") String status) {

        static OrderInvoiceResponse of(Orders.OrderInvoice invoice) {
            return invoice == null
                    ? null
                    : new OrderInvoiceResponse(invoice.id(), invoice.number(), invoice.status());
        }
    }

    record OrderResponse(
            @Schema(description = "Identifier") UUID id,
            @Schema(description = "Number for people", example = "SO-2026-00001") String number,
            @Schema(description = "Where the order is on its way") String status,
            @Schema(description = "Customer") UUID customerId,
            @Schema(description = "Current name of the customer") String customerName,
            @Schema(description = "The customer takes the goods from the warehouse") boolean pickup,
            @Schema(description = "Where the goods go. For a pickup the address of the warehouse")
                    AddressBody deliveryAddress,
            @Schema(description = "Lines in the order in which they were given")
                    List<OrderLineResponse> lines,
            @Schema(description = "Sum of the lines") MoneyBody netTotal,
            @Schema(description = "Rate of the prices, from the day of the order. Null in PLN")
                    ExchangeRateBody exchangeRate,
            @Schema(description = "When the order was created") Instant createdAt,
            @Schema(description = "Name of the person who created it") String createdByName,
            @Schema(description = "Null when it was not shipped", nullable = true)
                    Instant shippedAt,
            @Schema(description = "Null when it was not delivered", nullable = true)
                    Instant deliveredAt,
            @Schema(description = "Null when it was not cancelled", nullable = true)
                    Instant cancelledAt,
            @Schema(
                            description =
                                    "Invoice that is not cancelled, also a draft. With one the order cannot be cancelled")
                    OrderInvoiceResponse invoice,
            @Schema(description = "Send it back with a change") long version) {

        static OrderResponse of(Orders.Shown shown) {
            var order = shown.order();
            return new OrderResponse(
                    order.id(),
                    order.number(),
                    order.status().code(),
                    order.customerId(),
                    shown.customerName(),
                    order.delivery().pickup(),
                    AddressBody.of(order.delivery().address()),
                    order.lines().stream().map(OrderLineResponse::of).toList(),
                    MoneyBody.of(shown.netTotal()),
                    ExchangeRateBody.of(shown.exchangeRate()),
                    shown.createdAt(),
                    shown.createdByName(),
                    shown.shippedAt(),
                    shown.deliveredAt(),
                    shown.cancelledAt(),
                    OrderInvoiceResponse.of(shown.invoice()),
                    order.version());
        }
    }

    private final Orders orders;

    OrderReadController(Orders orders) {
        this.orders = orders;
    }

    @GetMapping
    @RequirePermission(Permission.ORDERS_READ)
    @Operation(
            summary = "List orders",
            description =
                    "A page from the newest one and the information whether there is another one, without the total.")
    ResponseEntity<Chunk<OrderSummaryResponse>> listOrders(
            @Parameter(description = "Part of the number or of the name of the customer")
                    @RequestParam(required = false)
                    String search,
            @Parameter(description = "Only orders in this status") @RequestParam(required = false)
                    String status,
            @Parameter(description = "Only orders of this customer") @RequestParam(required = false)
                    UUID customerId,
            @Parameter(
                            description =
                                    "True for orders with an active invoice. False for those that still need one, so without the cancelled ones")
                    @RequestParam(required = false)
                    Boolean invoiced,
            @Parameter(description = "Page, counted from 0")
                    @RequestParam(defaultValue = "0")
                    @Min(0)
                    @Max(10_000)
                    int page,
            @Parameter(description = "Orders on a page")
                    @RequestParam(defaultValue = "20")
                    @Min(1)
                    @Max(100)
                    int size) {
        return Problems.respond(
                filter(search, status, customerId, invoiced),
                filter ->
                        ResponseEntity.ok(
                                orders.list(filter, page, size).map(OrderSummaryResponse::of)));
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.ORDERS_READ)
    @Operation(summary = "Get an order")
    ResponseEntity<OrderResponse> getOrder(
            @Parameter(description = "Order to read") @PathVariable UUID id) {
        Result<Orders.Shown> found =
                orders.show(id)
                        .map(Result::ok)
                        .orElseGet(() -> Result.refused(GeneralErrors.NOT_FOUND));
        return Problems.respond(found, order -> ResponseEntity.ok(OrderResponse.of(order)));
    }

    private static Result<Orders.Filter> filter(
            String search, String status, UUID customerId, Boolean invoiced) {
        var checks = new Checks();
        var text = isBlank(search) ? null : checks.text("search", search, 200);
        var checkedStatus =
                isBlank(status) ? null : OrderStatus.check(checks, "status", status).orElse(null);
        return checks.failed()
                ? checks.refused()
                : Result.ok(new Orders.Filter(text, checkedStatus, customerId, invoiced));
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
