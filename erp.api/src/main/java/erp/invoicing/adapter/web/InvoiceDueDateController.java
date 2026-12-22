package erp.invoicing.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.invoicing.application.ChangeDueDate;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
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
class InvoiceDueDateController {

    record ChangeInvoiceDueDateRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(description = "Last day to pay") LocalDate dueDate) {}

    private final ChangeDueDate changeDueDate;

    InvoiceDueDateController(ChangeDueDate changeDueDate) {
        this.changeDueDate = changeDueDate;
    }

    @PutMapping("/{id}/due-date")
    @RequirePermission(Permission.INVOICES_MANAGE)
    @Operation(
            summary = "Change the due date of a draft",
            description = "A date from the past is saved, but the invoice cannot be sent with it.")
    ResponseEntity<VersionResponse> changeInvoiceDueDate(
            @Parameter(description = "Draft to change") @PathVariable UUID id,
            @RequestBody ChangeInvoiceDueDateRequest request) {
        return version(changeDueDate.handle(id, request.version(), request.dueDate()));
    }
}
