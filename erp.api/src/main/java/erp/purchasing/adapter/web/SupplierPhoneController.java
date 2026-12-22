package erp.purchasing.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.purchasing.application.ChangeSupplierPhone;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import erp.shared.domain.Phone;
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
class SupplierPhoneController {

    record ChangeSupplierPhoneRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(
                            description = "Digits, spaces and + - ( ), may be empty",
                            maxLength = Phone.MAX_LENGTH)
                    String phone) {}

    private final ChangeSupplierPhone changeSupplierPhone;

    SupplierPhoneController(ChangeSupplierPhone changeSupplierPhone) {
        this.changeSupplierPhone = changeSupplierPhone;
    }

    @PutMapping("/{id}/phone")
    @RequirePermission(Permission.SUPPLIERS_MANAGE)
    @Operation(
            summary = "Change the phone of a supplier",
            description = "An empty text removes it.")
    ResponseEntity<VersionResponse> changeSupplierPhone(
            @Parameter(description = "Supplier to change") @PathVariable UUID id,
            @RequestBody ChangeSupplierPhoneRequest request) {
        return version(changeSupplierPhone.handle(id, request.version(), request.phone()));
    }
}
