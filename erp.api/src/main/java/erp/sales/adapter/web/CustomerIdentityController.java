package erp.sales.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.sales.application.ChangeCustomerDetails;
import erp.sales.domain.CustomerIdentity;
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
@RequestMapping("/api/customers")
@Tag(name = "customers")
class CustomerIdentityController {

    record ChangeCustomerDetailsRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(description = "A company or a private person") String kind,
            @Schema(
                            description = "Name of the company, or the first and last name",
                            maxLength = CustomerIdentity.MAX_NAME)
                    String name,
            @Schema(description = "Required for a company, null for a person")
                    TaxNumberBody taxNumber) {}

    private final ChangeCustomerDetails changeCustomerDetails;

    CustomerIdentityController(ChangeCustomerDetails changeCustomerDetails) {
        this.changeCustomerDetails = changeCustomerDetails;
    }

    @PutMapping("/{id}/details")
    @RequirePermission(Permission.CUSTOMERS_MANAGE)
    @Operation(
            summary = "Change the kind, the name and the tax number of a customer",
            description = "Documents already sent keep the old ones.")
    ResponseEntity<VersionResponse> changeCustomerDetails(
            @Parameter(description = "Customer to change") @PathVariable UUID id,
            @RequestBody ChangeCustomerDetailsRequest request) {
        return version(
                changeCustomerDetails.handle(
                        id,
                        request.version(),
                        request.kind(),
                        request.name(),
                        TaxNumberBody.toInput(request.taxNumber())));
    }
}
