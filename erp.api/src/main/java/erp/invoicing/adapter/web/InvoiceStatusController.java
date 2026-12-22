package erp.invoicing.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.invoicing.application.CancelInvoice;
import erp.invoicing.application.PayInvoice;
import erp.shared.adapter.web.Changes.VersionRequest;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
class InvoiceStatusController {

    private final PayInvoice payInvoice;
    private final CancelInvoice cancelInvoice;

    InvoiceStatusController(PayInvoice payInvoice, CancelInvoice cancelInvoice) {
        this.payInvoice = payInvoice;
        this.cancelInvoice = cancelInvoice;
    }

    @PostMapping("/{id}/pay")
    @RequirePermission(Permission.INVOICES_MANAGE)
    @Operation(
            summary = "Mark an invoice as paid",
            description = "Only a sent one, and always the whole amount. It cannot be undone.")
    ResponseEntity<VersionResponse> payInvoice(
            @Parameter(description = "Invoice to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(payInvoice.handle(id, request.version()));
    }

    @PostMapping("/{id}/cancel")
    @RequirePermission(Permission.INVOICES_MANAGE)
    @Operation(
            summary = "Cancel an invoice",
            description =
                    "Not a paid one. It keeps its number, and its order may get another invoice.")
    ResponseEntity<VersionResponse> cancelInvoice(
            @Parameter(description = "Invoice to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(cancelInvoice.handle(id, request.version()));
    }
}
