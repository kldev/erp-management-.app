package erp.sales.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.sales.application.ChangeCustomerStatus;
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
@RequestMapping("/api/customers")
@Tag(name = "customers")
class CustomerStatusController {

    private final ChangeCustomerStatus changeCustomerStatus;

    CustomerStatusController(ChangeCustomerStatus changeCustomerStatus) {
        this.changeCustomerStatus = changeCustomerStatus;
    }

    @PostMapping("/{id}/deactivate")
    @RequirePermission(Permission.CUSTOMERS_MANAGE)
    @Operation(
            summary = "Deactivate a customer",
            description = "It cannot be chosen in a new order or invoice. The open ones go on.")
    ResponseEntity<VersionResponse> deactivateCustomer(
            @Parameter(description = "Customer to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(changeCustomerStatus.deactivate(id, request.version()));
    }

    @PostMapping("/{id}/activate")
    @RequirePermission(Permission.CUSTOMERS_MANAGE)
    @Operation(summary = "Activate a customer")
    ResponseEntity<VersionResponse> activateCustomer(
            @Parameter(description = "Customer to change") @PathVariable UUID id,
            @RequestBody VersionRequest request) {
        return version(changeCustomerStatus.activate(id, request.version()));
    }
}
