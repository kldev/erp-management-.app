package erp.purchasing.adapter.web;

import erp.purchasing.application.ApprovalForecast;
import erp.purchasing.application.PurchaseOrders;
import erp.purchasing.domain.PurchaseOrderStatus;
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
@RequestMapping("/api/purchases")
@Tag(name = "purchases")
class PurchaseReadController {

    record PurchaseSummaryResponse(
            @Schema(description = "Identifier") UUID id,
            @Schema(description = "Number for people", example = "PO-2026-00001") String number,
            @Schema(description = "When the purchase was created") Instant createdAt,
            @Schema(description = "Supplier") UUID supplierId,
            @Schema(description = "Current name of the supplier") String supplierName,
            @Schema(description = "Where the purchase is on its way") String status,
            @Schema(description = "Sum of the lines") MoneyBody netTotal) {

        static PurchaseSummaryResponse of(PurchaseOrders.Summary purchase) {
            return new PurchaseSummaryResponse(
                    purchase.id(),
                    purchase.number(),
                    purchase.createdAt(),
                    purchase.supplierId(),
                    purchase.supplierName(),
                    purchase.status().code(),
                    MoneyBody.of(purchase.netTotal()));
        }
    }

    record PurchaseLineResponse(
            @Schema(description = "Product") UUID productId,
            @Schema(description = "Code of the product when the line was saved") String sku,
            @Schema(description = "Name of the product when the line was saved") String productName,
            @Schema(description = "Kind of the VAT rate when the line was saved")
                    String vatCategory,
            @Schema(description = "Whole pieces") int quantity,
            @Schema(description = "Net price of one piece from the supplier") MoneyBody unitCost,
            @Schema(description = "Net amount of the line") MoneyBody net,
            @Schema(description = "A draft with a product inactive now cannot be submitted")
                    boolean productActive) {

        static PurchaseLineResponse of(PurchaseOrders.ShownLine shown) {
            var line = shown.line();
            return new PurchaseLineResponse(
                    line.productId(),
                    line.sku(),
                    line.productName(),
                    line.vatCategory().code(),
                    line.quantity(),
                    MoneyBody.of(line.unitCost()),
                    MoneyBody.of(line.net()),
                    shown.productActive());
        }
    }

    record PurchaseAuthorResponse(
            @Schema(description = "Identifier of the person") UUID id,
            @Schema(description = "Name of the person") String name) {}

    record PurchaseMoveResponse(
            @Schema(description = "Name of the person") String personName,
            @Schema(description = "When it happened") Instant at) {

        static PurchaseMoveResponse of(PurchaseOrders.Move move) {
            return move == null ? null : new PurchaseMoveResponse(move.personName(), move.at());
        }
    }

    record PurchaseResponse(
            @Schema(description = "Identifier") UUID id,
            @Schema(description = "Number for people", example = "PO-2026-00001") String number,
            @Schema(description = "Where the purchase is on its way") String status,
            @Schema(description = "Supplier") UUID supplierId,
            @Schema(description = "Current name of the supplier") String supplierName,
            @Schema(description = "Who changed the content last") PurchaseAuthorResponse author,
            @Schema(description = "Lines in the order in which they were given")
                    List<PurchaseLineResponse> lines,
            @Schema(description = "Sum of the lines") MoneyBody netTotal,
            @Schema(description = "Sum of the lines in PLN. Null in PLN and before the submission")
                    MoneyBody netTotalInPln,
            @Schema(description = "Rate from the day of the submission. Null in PLN and before it")
                    ExchangeRateBody exchangeRate,
            @Schema(
                            description =
                                    "The amount is so large that its author may not approve it. Before the submission at the rate for today, and null when there is none",
                            nullable = true)
                    Boolean needsAnotherApprover,
            @Schema(description = "When the purchase was created") Instant createdAt,
            @Schema(description = "Null when it was not submitted", nullable = true)
                    Instant submittedAt,
            @Schema(description = "Null when it was not approved") PurchaseMoveResponse approval,
            @Schema(description = "Null when the goods have not come") PurchaseMoveResponse receipt,
            @Schema(description = "Null when it was not cancelled", nullable = true)
                    Instant cancelledAt,
            @Schema(description = "Send it back with a change") long version) {

        static PurchaseResponse of(PurchaseOrders.Shown shown, Boolean needsAnotherApprover) {
            var purchase = shown.purchase();
            var total = purchase.netTotal();
            var rate = purchase.exchangeRate();
            return new PurchaseResponse(
                    purchase.id(),
                    purchase.number(),
                    purchase.status().code(),
                    purchase.supplierId(),
                    shown.supplierName(),
                    new PurchaseAuthorResponse(purchase.authorId(), shown.authorName()),
                    shown.lines().stream().map(PurchaseLineResponse::of).toList(),
                    MoneyBody.of(total),
                    rate == null ? null : MoneyBody.of(rate.toPln(total)),
                    ExchangeRateBody.of(rate),
                    needsAnotherApprover,
                    shown.createdAt(),
                    shown.submittedAt(),
                    PurchaseMoveResponse.of(shown.approval()),
                    PurchaseMoveResponse.of(shown.receipt()),
                    shown.cancelledAt(),
                    purchase.version());
        }
    }

    private final PurchaseOrders purchases;
    private final ApprovalForecast forecast;

    PurchaseReadController(PurchaseOrders purchases, ApprovalForecast forecast) {
        this.purchases = purchases;
        this.forecast = forecast;
    }

    @GetMapping
    @RequirePermission(Permission.PURCHASES_READ)
    @Operation(
            summary = "List purchases",
            description =
                    "A page from the newest one and the information whether there is another one, without the total.")
    ResponseEntity<Chunk<PurchaseSummaryResponse>> listPurchases(
            @Parameter(description = "Part of the number or of the name of the supplier")
                    @RequestParam(required = false)
                    String search,
            @Parameter(description = "Only purchases in this status")
                    @RequestParam(required = false)
                    String status,
            @Parameter(description = "Only purchases from this supplier")
                    @RequestParam(required = false)
                    UUID supplierId,
            @Parameter(description = "Page, counted from 0")
                    @RequestParam(defaultValue = "0")
                    @Min(0)
                    @Max(10_000)
                    int page,
            @Parameter(description = "Purchases on a page")
                    @RequestParam(defaultValue = "20")
                    @Min(1)
                    @Max(100)
                    int size) {
        return Problems.respond(
                filter(search, status, supplierId),
                filter ->
                        ResponseEntity.ok(
                                purchases
                                        .list(filter, page, size)
                                        .map(PurchaseSummaryResponse::of)));
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.PURCHASES_READ)
    @Operation(summary = "Get a purchase")
    ResponseEntity<PurchaseResponse> getPurchase(
            @Parameter(description = "Purchase to read") @PathVariable UUID id) {
        Result<PurchaseOrders.Shown> found =
                purchases
                        .show(id)
                        .map(Result::ok)
                        .orElseGet(() -> Result.refused(GeneralErrors.NOT_FOUND));
        return Problems.respond(
                found,
                shown ->
                        ResponseEntity.ok(
                                PurchaseResponse.of(
                                        shown,
                                        forecast.needsAnotherPerson(shown.purchase())
                                                .orElse(null))));
    }

    private static Result<PurchaseOrders.Filter> filter(
            String search, String status, UUID supplierId) {
        var checks = new Checks();
        var text = isBlank(search) ? null : checks.text("search", search, 200);
        var checkedStatus =
                isBlank(status)
                        ? null
                        : PurchaseOrderStatus.check(checks, "status", status).orElse(null);
        return checks.failed()
                ? checks.refused()
                : Result.ok(new PurchaseOrders.Filter(text, checkedStatus, supplierId));
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
