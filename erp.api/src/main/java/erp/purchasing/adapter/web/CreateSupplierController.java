package erp.purchasing.adapter.web;

import erp.purchasing.application.CreateSupplier;
import erp.purchasing.domain.SupplierDetails;
import erp.purchasing.domain.SupplierIdentity;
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
@RequestMapping("/api/suppliers")
@Tag(name = "suppliers")
class CreateSupplierController {

    record CreateSupplierRequest(
            @Schema(description = "Name of the company", maxLength = SupplierIdentity.MAX_NAME)
                    String name,
            @Schema(description = "Its format depends on the country") TaxNumberBody taxNumber,
            @Schema(description = "May be empty", maxLength = Email.MAX_LENGTH) String email,
            @Schema(
                            description = "Digits, spaces and + - ( ), may be empty",
                            maxLength = Phone.MAX_LENGTH)
                    String phone,
            @Schema(description = "Address of the company") AddressBody address) {

        SupplierDetails.Input toInput() {
            return new SupplierDetails.Input(
                    name,
                    TaxNumberBody.toInput(taxNumber),
                    email,
                    phone,
                    AddressBody.toInput(address));
        }
    }

    private final CreateSupplier createSupplier;

    CreateSupplierController(CreateSupplier createSupplier) {
        this.createSupplier = createSupplier;
    }

    @PostMapping
    @RequirePermission(Permission.SUPPLIERS_MANAGE)
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @Operation(summary = "Create a supplier")
    ResponseEntity<CreatedResponse> createSupplier(@RequestBody CreateSupplierRequest request) {
        return Problems.respond(
                createSupplier.handle(request.toInput()),
                id ->
                        ResponseEntity.created(URI.create("/api/suppliers/" + id))
                                .body(new CreatedResponse(id, 1)));
    }
}
