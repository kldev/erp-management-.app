package erp.sales.adapter.web;

import static erp.shared.adapter.web.Changes.version;

import erp.sales.application.ChangeCustomer;
import erp.sales.domain.CustomerDetails;
import erp.sales.domain.CustomerIdentity;
import erp.shared.adapter.web.AddressBody;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Changes.VersionResponse;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.adapter.web.TaxNumberBody;
import erp.shared.domain.Email;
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
@RequestMapping("/api/customers")
@Tag(name = "customers")
class CustomerDetailsController {

    record ChangeCustomerRequest(
            @Schema(description = Changes.VERSION) Long version,
            @Schema(description = "A company or a private person") String kind,
            @Schema(
                            description = "Name of the company, or the first and last name",
                            maxLength = CustomerIdentity.MAX_NAME)
                    String name,
            @Schema(description = "Required for a company, null for a person")
                    TaxNumberBody taxNumber,
            @Schema(description = "May be empty", maxLength = Email.MAX_LENGTH) String email,
            @Schema(
                            description = "Digits, spaces and + - ( ), may be empty",
                            maxLength = Phone.MAX_LENGTH)
                    String phone,
            @Schema(description = "Address for the invoice") AddressBody address) {
        CustomerDetails.Input toInput() {
            return new CustomerDetails.Input(
                    kind,
                    name,
                    TaxNumberBody.toInput(taxNumber),
                    email,
                    phone,
                    AddressBody.toInput(address));
        }
    }

    private final ChangeCustomer changeCustomer;

    CustomerDetailsController(ChangeCustomer changeCustomer) {
        this.changeCustomer = changeCustomer;
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.CUSTOMERS_MANAGE)
    @Operation(summary = "Change all data of a customer")
    ResponseEntity<VersionResponse> changeCustomer(
            @Parameter(description = "Customer to change") @PathVariable UUID id,
            @RequestBody ChangeCustomerRequest request) {
        return version(changeCustomer.handle(id, request.version(), request.toInput()));
    }
}
