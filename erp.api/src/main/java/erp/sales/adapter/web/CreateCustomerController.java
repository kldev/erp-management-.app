package erp.sales.adapter.web;

import erp.sales.application.CreateCustomer;
import erp.sales.domain.CustomerDetails;
import erp.sales.domain.CustomerIdentity;
import erp.shared.adapter.web.AddressBody;
import erp.shared.adapter.web.Changes.CreatedResponse;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.adapter.web.TaxNumberBody;
import erp.shared.domain.Email;
import erp.shared.domain.Permission;
import erp.shared.domain.Phone;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
@Tag(name = "customers")
class CreateCustomerController {

    record CreateCustomerRequest(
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

    private final CreateCustomer createCustomer;

    CreateCustomerController(CreateCustomer createCustomer) {
        this.createCustomer = createCustomer;
    }

    @PostMapping
    @RequirePermission(Permission.CUSTOMERS_MANAGE)
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @Operation(summary = "Create a customer")
    ResponseEntity<CreatedResponse> createCustomer(@RequestBody CreateCustomerRequest request) {
        return Problems.respond(
                createCustomer.handle(request.toInput()),
                id ->
                        ResponseEntity.created(URI.create("/api/customers/" + id))
                                .body(new CreatedResponse(id, 1)));
    }
}
