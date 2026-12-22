package erp.invoicing.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.invoicing.application.ChangeInvoice;
import erp.invoicing.domain.InvoiceDraft;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/invoices")
@Tag(name = "invoices")
class ChangeInvoiceController {

    record ChangeInvoiceRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(description = "Active customer, or the one already on the invoice")
                    UUID customerId,
            @Schema(description = "Currency of the whole invoice, also of all prices")
                    String currency,
            @Schema(description = "Last day to pay") LocalDate dueDate,
            @Schema(description = "From 1 to 100 lines, instead of all the current ones")
                    List<InvoiceLineRequest> lines) {

        InvoiceDraft.Input toInput() {
            return new InvoiceDraft.Input(
                    customerId, currency, dueDate, InvoiceLineRequest.toInput(lines));
        }
    }

    private final ChangeInvoice changeInvoice;

    ChangeInvoiceController(ChangeInvoice changeInvoice) {
        this.changeInvoice = changeInvoice;
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.INVOICES_MANAGE)
    @Operation(
            summary = "Change a draft without an order",
            description = "A draft made from an order may change only its due date.")
    ResponseEntity<VersionResponse> changeInvoice(
            @Parameter(description = "Draft to change") @PathVariable UUID id,
            @RequestBody ChangeInvoiceRequest request) {
        return version(changeInvoice.handle(id, request.version(), request.toInput()));
    }
}
