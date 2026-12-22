package erp.invoicing.adapter.web;

import erp.invoicing.application.Invoices;
import erp.invoicing.domain.Buyer;
import erp.invoicing.domain.InvoiceLine;
import erp.invoicing.domain.InvoiceStatus;
import erp.shared.adapter.web.AddressBody;
import erp.shared.adapter.web.ExchangeRateBody;
import erp.shared.adapter.web.MoneyBody;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.adapter.web.TaxNumberBody;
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
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/invoices")
@Tag(name = "invoices")
class InvoiceReadController {

    record InvoiceOrderResponse(
            @Schema(description = "Identifier of the order") UUID id,
            @Schema(description = "Number for people", example = "SO-2026-00001") String number) {

        static InvoiceOrderResponse of(UUID id, String number) {
            return id == null ? null : new InvoiceOrderResponse(id, number);
        }
    }

    record InvoiceSummaryResponse(
            @Schema(description = "Identifier") UUID id,
            @Schema(
                            description = "Null for an invoice that was never sent",
                            example = "INV-2026-00001",
                            nullable = true)
                    String number,
            @Schema(description = "Null for an invoice without an order")
                    InvoiceOrderResponse order,
            @Schema(description = "Customer") UUID customerId,
            @Schema(description = "Name on the invoice. For a draft the current one")
                    String buyerName,
            @Schema(description = "Where the invoice is on its way") String status,
            @Schema(description = "Sent, not paid, and the due date has passed") boolean overdue,
            @Schema(description = "Null for an invoice that was never sent", nullable = true)
                    LocalDate issueDate,
            @Schema(description = "Last day to pay") LocalDate dueDate,
            @Schema(description = "Amount to pay") MoneyBody grossTotal) {

        static InvoiceSummaryResponse of(Invoices.Summary invoice) {
            return new InvoiceSummaryResponse(
                    invoice.id(),
                    invoice.number(),
                    InvoiceOrderResponse.of(invoice.orderId(), invoice.orderNumber()),
                    invoice.customerId(),
                    invoice.buyerName(),
                    invoice.status().code(),
                    invoice.overdue(),
                    invoice.issueDate(),
                    invoice.dueDate(),
                    MoneyBody.of(invoice.grossTotal()));
        }
    }

    record BuyerResponse(
            @Schema(description = "A company or a private person") String kind,
            @Schema(description = "Name of the company, or the first and last name") String name,
            @Schema(description = "Null for a person") TaxNumberBody taxNumber,
            @Schema(description = "Address for the invoice") AddressBody address) {

        static BuyerResponse of(Buyer buyer) {
            return new BuyerResponse(
                    buyer.kind().code(),
                    buyer.name(),
                    TaxNumberBody.of(buyer.taxNumber()),
                    AddressBody.of(buyer.address()));
        }
    }

    record InvoiceLineResponse(
            @Schema(
                            description = "Code of the product. Null for a line without an order",
                            nullable = true)
                    String sku,
            @Schema(description = "What is sold") String name,
            @Schema(description = "Kind of the VAT rate") String vatCategory,
            @Schema(description = "Whole pieces") int quantity,
            @Schema(description = "Net price of one piece before the discount") MoneyBody unitPrice,
            @Schema(description = "Percent with two decimal places", example = "10.00")
                    String discount,
            @Schema(description = "Net amount of the line after the discount") MoneyBody net,
            @Schema(description = "Percent with two decimal places", example = "23.00")
                    String vatRate,
            @Schema(description = "VAT, rounded on this line") MoneyBody vat,
            @Schema(description = "Gross amount of the line") MoneyBody gross,
            @Schema(
                            description =
                                    "VAT in PLN, rounded on this line. Null in PLN and before sending")
                    MoneyBody vatInPln) {

        static InvoiceLineResponse of(InvoiceLine line) {
            var item = line.item();
            return new InvoiceLineResponse(
                    item.sku(),
                    item.name(),
                    item.vatCategory().code(),
                    item.quantity(),
                    MoneyBody.of(item.unitPrice()),
                    item.discount().toPlainString(),
                    MoneyBody.of(item.net()),
                    line.tax().rate().toPlainString(),
                    MoneyBody.of(line.vat()),
                    MoneyBody.of(line.gross()),
                    MoneyBody.ofNullable(line.vatInPln()));
        }
    }

    record InvoiceResponse(
            @Schema(description = "Identifier") UUID id,
            @Schema(
                            description = "Null for an invoice that was never sent",
                            example = "INV-2026-00001",
                            nullable = true)
                    String number,
            @Schema(description = "Where the invoice is on its way") String status,
            @Schema(description = "Sent, not paid, and the due date has passed") boolean overdue,
            @Schema(description = "Null for an invoice without an order")
                    InvoiceOrderResponse order,
            @Schema(description = "Customer") UUID customerId,
            @Schema(
                            description =
                                    "Data from the day of sending. For a draft the current data of the customer")
                    BuyerResponse buyer,
            @Schema(description = "Null for an invoice that was never sent", nullable = true)
                    LocalDate issueDate,
            @Schema(description = "Last day to pay") LocalDate dueDate,
            @Schema(description = "Lines in the order in which they were given")
                    List<InvoiceLineResponse> lines,
            @Schema(description = "Sums of the lines") InvoiceTotalsResponse totals,
            @Schema(
                            description =
                                    "Rate of the VAT in PLN, from the issue date. Null in PLN and before sending")
                    ExchangeRateBody exchangeRate,
            @Schema(description = "When the invoice was created") Instant createdAt,
            @Schema(description = "Name of the person who created it") String createdByName,
            @Schema(description = "Null when it was not paid", nullable = true) Instant paidAt,
            @Schema(description = "Null when it was not cancelled", nullable = true)
                    Instant cancelledAt,
            @Schema(description = "Send it back with a change") long version) {

        static InvoiceResponse of(Invoices.Shown shown) {
            var invoice = shown.invoice();
            return new InvoiceResponse(
                    invoice.id(),
                    invoice.number(),
                    invoice.status().code(),
                    shown.overdue(),
                    InvoiceOrderResponse.of(invoice.orderId(), shown.orderNumber()),
                    invoice.customerId(),
                    BuyerResponse.of(shown.buyer()),
                    invoice.issueDate(),
                    invoice.dueDate(),
                    invoice.lines().stream().map(InvoiceLineResponse::of).toList(),
                    InvoiceTotalsResponse.of(invoice.totals()),
                    ExchangeRateBody.of(invoice.exchangeRate()),
                    shown.createdAt(),
                    shown.createdByName(),
                    shown.paidAt(),
                    shown.cancelledAt(),
                    invoice.version());
        }
    }

    private final Invoices invoices;

    InvoiceReadController(Invoices invoices) {
        this.invoices = invoices;
    }

    @GetMapping
    @RequirePermission(Permission.INVOICES_READ)
    @Operation(
            summary = "List invoices",
            description =
                    "A page from the newest one and the information whether there is another one, without the total.")
    ResponseEntity<Chunk<InvoiceSummaryResponse>> listInvoices(
            @Parameter(
                            description =
                                    "Part of the number of the invoice or its order, or of the name of the buyer")
                    @RequestParam(required = false)
                    String search,
            @Parameter(description = "Only invoices in this status") @RequestParam(required = false)
                    String status,
            @Parameter(description = "Only invoices that are overdue, or only the others")
                    @RequestParam(required = false)
                    Boolean overdue,
            @Parameter(description = "Only invoices of this customer")
                    @RequestParam(required = false)
                    UUID customerId,
            @Parameter(description = "Page, counted from 0")
                    @RequestParam(defaultValue = "0")
                    @Min(0)
                    @Max(10_000)
                    int page,
            @Parameter(description = "Invoices on a page")
                    @RequestParam(defaultValue = "20")
                    @Min(1)
                    @Max(100)
                    int size) {
        return Problems.respond(
                filter(search, status, overdue, customerId),
                filter ->
                        ResponseEntity.ok(
                                invoices.list(filter, page, size).map(InvoiceSummaryResponse::of)));
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.INVOICES_READ)
    @Operation(summary = "Get an invoice")
    ResponseEntity<InvoiceResponse> getInvoice(
            @Parameter(description = "Invoice to read") @PathVariable UUID id) {
        Result<Invoices.Shown> found =
                invoices.show(id)
                        .map(Result::ok)
                        .orElseGet(() -> Result.refused(GeneralErrors.NOT_FOUND));
        return Problems.respond(found, invoice -> ResponseEntity.ok(InvoiceResponse.of(invoice)));
    }

    private static Result<Invoices.Filter> filter(
            String search, String status, Boolean overdue, UUID customerId) {
        var checks = new Checks();
        var text = isBlank(search) ? null : checks.text("search", search, 200);
        var checkedStatus =
                isBlank(status) ? null : InvoiceStatus.check(checks, "status", status).orElse(null);
        return checks.failed()
                ? checks.refused()
                : Result.ok(new Invoices.Filter(text, checkedStatus, overdue, customerId));
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
