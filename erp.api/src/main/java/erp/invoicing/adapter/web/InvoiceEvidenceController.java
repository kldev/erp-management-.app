package erp.invoicing.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.invoicing.application.ChangeEvidence;
import erp.invoicing.domain.ExportEvidence;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionRequest;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/invoices")
@Tag(name = "invoices")
class InvoiceEvidenceController {

    record AddEvidenceRequest(
            @Schema(description = "What document it is") String kind,
            @Schema(description = "Number of the document, up to 100 characters")
                    String documentNumber,
            @Schema(description = "Date of the document, not later than today")
                    LocalDate documentDate,
            @Schema(description = Changes.VERSION) Long version) {}

    private final ChangeEvidence changeEvidence;

    InvoiceEvidenceController(ChangeEvidence changeEvidence) {
        this.changeEvidence = changeEvidence;
    }

    @PostMapping("/{id}/evidence")
    @RequirePermission(Permission.INVOICES_MANAGE)
    @Operation(
            summary = "Add evidence of export",
            description =
                    "Only to a sent or paid invoice with 0% VAT for the EU. The same document added again changes nothing.")
    ResponseEntity<VersionResponse> addInvoiceEvidence(
            @Parameter(description = "Invoice of the goods") @PathVariable UUID id,
            @RequestBody AddEvidenceRequest request) {
        return version(
                changeEvidence.add(
                        id,
                        request.version(),
                        new ExportEvidence.Input(
                                request.kind(), request.documentNumber(), request.documentDate())));
    }

    @PostMapping("/{id}/evidence/{evidenceId}/remove")
    @RequirePermission(Permission.INVOICES_MANAGE)
    @Operation(
            summary = "Remove evidence of export",
            description = "For a mistake. The history keeps what was removed and by whom.")
    ResponseEntity<VersionResponse> removeInvoiceEvidence(
            @Parameter(description = "Invoice of the goods") @PathVariable UUID id,
            @Parameter(description = "Evidence to remove") @PathVariable UUID evidenceId,
            @RequestBody VersionRequest request) {
        return version(changeEvidence.remove(id, evidenceId, request.version()));
    }
}
