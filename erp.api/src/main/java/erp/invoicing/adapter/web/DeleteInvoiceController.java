package erp.invoicing.adapter.web;

import erp.invoicing.application.DeleteInvoice;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/invoices")
@Tag(name = "invoices")
class DeleteInvoiceController {

    private final DeleteInvoice deleteInvoice;

    DeleteInvoiceController(DeleteInvoice deleteInvoice) {
        this.deleteInvoice = deleteInvoice;
    }

    @DeleteMapping("/{id}")
    @RequirePermission(Permission.INVOICES_MANAGE)
    @ApiResponse(responseCode = "204", useReturnTypeSchema = true)
    @Operation(
            summary = "Delete a draft",
            description = "It has no number yet, so it leaves no gap. A sent invoice is cancelled.")
    ResponseEntity<Void> deleteInvoice(
            @Parameter(description = "Draft to delete") @PathVariable UUID id,
            @Parameter(description = Changes.VERSION) @RequestParam long version) {
        return Problems.respond(
                deleteInvoice.handle(id, version), _ -> ResponseEntity.noContent().build());
    }
}
