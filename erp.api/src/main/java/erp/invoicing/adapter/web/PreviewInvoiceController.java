package erp.invoicing.adapter.web;

import erp.invoicing.application.PreviewInvoice;
import erp.invoicing.domain.InvoiceLine;
import erp.shared.adapter.web.MoneyBody;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/invoices")
@Tag(name = "invoices")
class PreviewInvoiceController {

    record PreviewInvoiceRequest(
            @Schema(description = "Currency of the whole invoice, also of all prices")
                    String currency,
            @Schema(description = "From 1 to 100 lines") List<InvoiceLineRequest> lines) {}

    record PreviewInvoiceLineResponse(
            @Schema(description = "Net amount of the line") MoneyBody net,
            @Schema(description = "Percent with two decimal places", example = "23.00")
                    String vatRate,
            @Schema(description = "VAT, rounded on this line") MoneyBody vat,
            @Schema(description = "Gross amount of the line") MoneyBody gross) {

        static PreviewInvoiceLineResponse of(InvoiceLine line) {
            return new PreviewInvoiceLineResponse(
                    MoneyBody.of(line.item().net()),
                    line.tax().rate().toPlainString(),
                    MoneyBody.of(line.vat()),
                    MoneyBody.of(line.gross()));
        }
    }

    record PreviewInvoiceResponse(
            @Schema(description = "Lines in the same order as in the request")
                    List<PreviewInvoiceLineResponse> lines,
            @Schema(description = "Sums of the lines") InvoiceTotalsResponse totals) {}

    private final PreviewInvoice previewInvoice;

    PreviewInvoiceController(PreviewInvoice previewInvoice) {
        this.previewInvoice = previewInvoice;
    }

    @PostMapping("/preview")
    @RequirePermission(Permission.INVOICES_MANAGE)
    @Operation(
            summary = "Count an invoice without saving it",
            description = "With the VAT rates of today. Sending counts the VAT once more.")
    ResponseEntity<PreviewInvoiceResponse> previewInvoice(
            @RequestBody PreviewInvoiceRequest request) {
        return Problems.respond(
                previewInvoice.handle(
                        request.currency(), InvoiceLineRequest.toInput(request.lines())),
                preview ->
                        ResponseEntity.ok(
                                new PreviewInvoiceResponse(
                                        preview.lines().stream()
                                                .map(PreviewInvoiceLineResponse::of)
                                                .toList(),
                                        InvoiceTotalsResponse.of(preview.totals()))));
    }
}
