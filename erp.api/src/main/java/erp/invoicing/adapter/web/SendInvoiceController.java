package erp.invoicing.adapter.web;

import erp.invoicing.application.SendInvoice;
import erp.shared.adapter.web.Changes.VersionRequest;
import erp.shared.adapter.web.MoneyBody;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/invoices")
@Tag(name = "invoices")
class SendInvoiceController {

    record SentInvoiceResponse(
            @Schema(description = "Version after the change. The same when nothing changed")
                    long version,
            @Schema(description = "Next number of the year", example = "INV-2026-00001")
                    String number,
            @Schema(description = "Amount to pay, with the VAT rates of the issue date")
                    MoneyBody grossTotal) {}

    private final SendInvoice sendInvoice;

    SendInvoiceController(SendInvoice sendInvoice) {
        this.sendInvoice = sendInvoice;
    }

    @PostMapping("/{id}/send")
    @RequirePermission(Permission.INVOICES_MANAGE)
    @Operation(
            summary = "Send an invoice",
            description =
                    "Only a draft whose due date has not passed. Gives it the number and today's date, and fixes the buyer and the VAT. No e-mail is sent.")
    ResponseEntity<SentInvoiceResponse> sendInvoice(
            @Parameter(description = "Draft to send") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return Problems.respond(
                sendInvoice.handle(id, request.version()),
                sent ->
                        ResponseEntity.ok(
                                new SentInvoiceResponse(
                                        sent.version(),
                                        sent.number(),
                                        MoneyBody.of(sent.grossTotal()))));
    }
}
