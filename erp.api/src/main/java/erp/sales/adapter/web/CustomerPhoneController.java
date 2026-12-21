package erp.sales.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.sales.application.ChangeCustomerPhone;
import erp.sales.domain.CustomerDetails;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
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
@RequestMapping("/api/customers")
@Tag(name = "customers")
class CustomerPhoneController {

    record ChangeCustomerPhoneRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(
                            description = "Digits, spaces and + - ( ), may be empty",
                            maxLength = CustomerDetails.MAX_PHONE)
                    String phone) {}

    private final ChangeCustomerPhone changeCustomerPhone;

    CustomerPhoneController(ChangeCustomerPhone changeCustomerPhone) {
        this.changeCustomerPhone = changeCustomerPhone;
    }

    @PutMapping("/{id}/phone")
    @RequirePermission(Permission.CUSTOMERS_MANAGE)
    @Operation(
            summary = "Change the phone of a customer",
            description = "An empty text removes it.")
    ResponseEntity<VersionResponse> changeCustomerPhone(
            @Parameter(description = "Customer to change") @PathVariable UUID id,
            @RequestBody ChangeCustomerPhoneRequest request) {
        return version(changeCustomerPhone.handle(id, request.version(), request.phone()));
    }
}
