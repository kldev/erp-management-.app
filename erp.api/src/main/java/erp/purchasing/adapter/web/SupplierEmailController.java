package erp.purchasing.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.purchasing.application.ChangeSupplierEmail;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Email;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/suppliers")
@Tag(name = "suppliers")
class SupplierEmailController {

    record ChangeSupplierEmailRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(description = "May be empty", maxLength = Email.MAX_LENGTH) String email) {}

    private final ChangeSupplierEmail changeSupplierEmail;

    SupplierEmailController(ChangeSupplierEmail changeSupplierEmail) {
        this.changeSupplierEmail = changeSupplierEmail;
    }

    @PutMapping("/{id}/email")
    @RequirePermission(Permission.SUPPLIERS_MANAGE)
    @Operation(
            summary = "Change the e-mail of a supplier",
            description = "An empty text removes it.")
    ResponseEntity<VersionResponse> changeSupplierEmail(
            @Parameter(description = "Supplier to change") @PathVariable UUID id,
            @RequestBody ChangeSupplierEmailRequest request) {
        return version(changeSupplierEmail.handle(id, request.version(), request.email()));
    }
}
