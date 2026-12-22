package erp.invoicing.adapter.web;

import erp.invoicing.application.Invoices;
import erp.invoicing.application.ShowInvoice;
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

    record ExportEvidenceResponse(
            @Schema(description = "Identifier") UUID id,
            @Schema(description = "What document it is") String kind,
            @Schema(description = "Number of the document") String documentNumber,
            @Schema(description = "Date of the document") LocalDate documentDate,
            @Schema(description = "When it was added") Instant addedAt,
            @Schema(description = "Name of the person who added it") String addedByName) {

        static ExportEvidenceResponse of(Invoices.ShownEvidence shown) {
            var evidence = shown.evidence();
            return new ExportEvidenceResponse(
                    evidence.id(),
                    evidence.kind().code(),
                    evidence.documentNumber(),
                    evidence.documentDate(),
                    shown.addedAt(),
                    shown.addedByName());
        }
    }

    record InvoiceVatNumberResponse(
            @Schema(description = "What is known on the issue date, and for a draft today")
                    String status,
            @Schema(description = "Null without a result", nullable = true) Instant checkedAt,
            @Schema(description = "Who gave the result, null without one") String source,
            @Schema(
                            description =
                                    "Person who confirmed the number without VIES, otherwise null",
                            nullable = true)
                    String confirmedBy,
            @Schema(description = "How that person checked it, otherwise null", nullable = true)
                    String note) {

        static InvoiceVatNumberResponse of(ShowInvoice.BuyerCheck buyerCheck) {
            return buyerCheck
                    .result()
                    .map(check ->
                            new InvoiceVatNumberResponse(
                                    check.valid() ? "valid" : "invalid",
                                    check.checkedAt(),
                                    check.manual() ? "manual" : "vies",
                                    check.confirmedBy(),
                                    check.note()))
                    .orElseGet(() ->
                            new InvoiceVatNumberResponse("not_checked", null, null, null, null));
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
            @Schema(description = "Country where the goods go") String deliveryCountry,
            @Schema(
                            description =
                                    "Check of the buyer's EU VAT number. Null when the VAT does not depend on it")
                    InvoiceVatNumberResponse vatNumberCheck,
            @Schema(description = "Null for an invoice that was never sent", nullable = true)
                    LocalDate issueDate,
            @Schema(description = "Last day to pay") LocalDate dueDate,
            @Schema(description = "Lines in the order in which they were given")
                    List<InvoiceLineResponse> lines,
            @Schema(description = "Sums of the lines") InvoiceTotalsResponse totals,
            @Schema(
                            description =
                                    "Sums that the draft would be sent with now. Null when they are the same, and when it cannot be sent before the VAT number is checked")
                    InvoiceTotalsResponse expectedTotals,
            @Schema(
                            description =
                                    "Rate of the VAT in PLN, from the issue date. Null in PLN and before sending")
                    ExchangeRateBody exchangeRate,
            @Schema(
                            description =
                                    "Documents saying that the goods with 0% VAT have left Poland, from the oldest one")
                    List<ExportEvidenceResponse> evidence,
            @Schema(description = "When the invoice was created") Instant createdAt,
            @Schema(description = "Name of the person who created it") String createdByName,
            @Schema(description = "Null when it was not paid", nullable = true) Instant paidAt,
            @Schema(description = "Null when it was not cancelled", nullable = true)
                    Instant cancelledAt,
            @Schema(description = "Send it back with a change") long version) {

        static InvoiceResponse of(ShowInvoice.Card card) {
            var shown = card.shown();
            var invoice = shown.invoice();
            return new InvoiceResponse(
                    invoice.id(),
                    invoice.number(),
                    invoice.status().code(),
                    shown.overdue(),
                    InvoiceOrderResponse.of(invoice.orderId(), shown.orderNumber()),
                    invoice.customerId(),
                    BuyerResponse.of(shown.buyer()),
                    invoice.deliveryCountry().value(),
                    card.buyerCheck().map(InvoiceVatNumberResponse::of).orElse(null),
                    invoice.issueDate(),
                    invoice.dueDate(),
                    invoice.lines().stream().map(InvoiceLineResponse::of).toList(),
                    InvoiceTotalsResponse.of(invoice.totals()),
                    card.expectedTotals().map(InvoiceTotalsResponse::of).orElse(null),
                    ExchangeRateBody.of(invoice.exchangeRate()),
                    shown.evidence().stream().map(ExportEvidenceResponse::of).toList(),
                    shown.createdAt(),
                    shown.createdByName(),
                    shown.paidAt(),
                    shown.cancelledAt(),
                    invoice.version());
        }
    }

    private final Invoices invoices;
    private final ShowInvoice showInvoice;

    InvoiceReadController(Invoices invoices, ShowInvoice showInvoice) {
        this.invoices = invoices;
        this.showInvoice = showInvoice;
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
            @Parameter(
                            description =
                                    "Only sent or paid invoices with 0% VAT for the EU and without evidence of export, or only the others")
                    @RequestParam(required = false)
                    Boolean evidenceMissing,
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
                filter(search, status, overdue, evidenceMissing, customerId),
                filter ->
                        ResponseEntity.ok(
                                invoices.list(filter, page, size).map(InvoiceSummaryResponse::of)));
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.INVOICES_READ)
    @Operation(summary = "Get an invoice")
    ResponseEntity<InvoiceResponse> getInvoice(
            @Parameter(description = "Invoice to read") @PathVariable UUID id) {
        return Problems.respond(
                showInvoice.handle(id), card -> ResponseEntity.ok(InvoiceResponse.of(card)));
    }

    private static Result<Invoices.Filter> filter(
            String search,
            String status,
            Boolean overdue,
            Boolean evidenceMissing,
            UUID customerId) {
        var checks = new Checks();
        var text = isBlank(search) ? null : checks.text("search", search, 200);
        var checkedStatus =
                isBlank(status) ? null : InvoiceStatus.check(checks, "status", status).orElse(null);
        return checks.failed()
                ? checks.refused()
                : Result.ok(
                        new Invoices.Filter(
                                text, checkedStatus, overdue, evidenceMissing, customerId));
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
