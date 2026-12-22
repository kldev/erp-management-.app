package erp.purchasing.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.purchasing.application.ChangeSupplierDetails;
import erp.purchasing.domain.SupplierIdentity;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.adapter.web.TaxNumberBody;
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
class SupplierIdentityController {

    record ChangeSupplierDetailsRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(description = "Name of the company", maxLength = SupplierIdentity.MAX_NAME)
                    String name,
            @Schema(description = "Its format depends on the country") TaxNumberBody taxNumber) {}

    private final ChangeSupplierDetails changeSupplierDetails;

    SupplierIdentityController(ChangeSupplierDetails changeSupplierDetails) {
        this.changeSupplierDetails = changeSupplierDetails;
    }

    @PutMapping("/{id}/details")
    @RequirePermission(Permission.SUPPLIERS_MANAGE)
    @Operation(summary = "Change the name and the tax number of a supplier")
    ResponseEntity<VersionResponse> changeSupplierDetails(
            @Parameter(description = "Supplier to change") @PathVariable UUID id,
            @RequestBody ChangeSupplierDetailsRequest request) {
        return version(
                changeSupplierDetails.handle(
                        id,
                        request.version(),
                        request.name(),
                        TaxNumberBody.toInput(request.taxNumber())));
    }
}
