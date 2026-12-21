package erp.sales.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.sales.application.ChangeCustomerEmail;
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
@RequestMapping("/api/customers")
@Tag(name = "customers")
class CustomerEmailController {

    record ChangeCustomerEmailRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(description = "May be empty", maxLength = Email.MAX_LENGTH) String email) {}

    private final ChangeCustomerEmail changeCustomerEmail;

    CustomerEmailController(ChangeCustomerEmail changeCustomerEmail) {
        this.changeCustomerEmail = changeCustomerEmail;
    }

    @PutMapping("/{id}/email")
    @RequirePermission(Permission.CUSTOMERS_MANAGE)
    @Operation(
            summary = "Change the e-mail of a customer",
            description = "An empty text removes it.")
    ResponseEntity<VersionResponse> changeCustomerEmail(
            @Parameter(description = "Customer to change") @PathVariable UUID id,
            @RequestBody ChangeCustomerEmailRequest request) {
        return version(changeCustomerEmail.handle(id, request.version(), request.email()));
    }
}
