package erp.sales.adapter.web;

import erp.sales.application.CustomerVatNumber;
import erp.shared.adapter.web.Changes;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
@Tag(name = "customers")
class CustomerVatNumberController {

    record ConfirmVatNumberRequest(
            @Schema(description = "How the number was checked, up to 200 characters") String note,
            @Schema(description = Changes.VERSION) Long version) {}

    record CustomerVatNumberResponse(
            @Schema(
                            description =
                                    "What is known today. Only a company with a number of another EU country needs the check")
                    String status,
            @Schema(description = "Null without a result", nullable = true) Instant checkedAt,
            @Schema(description = "Who gave the result, null without one") String source,
            @Schema(
                            description =
                                    "Person who confirmed the number without VIES, otherwise null",
                            nullable = true)
                    String confirmedBy,
            @Schema(description = "How that person checked it, otherwise null", nullable = true)
                    String note) {

        static CustomerVatNumberResponse of(CustomerVatNumber.State state) {
            return state.check()
                    .map(check ->
                            new CustomerVatNumberResponse(
                                    check.valid() ? "valid" : "invalid",
                                    check.checkedAt(),
                                    check.manual() ? "manual" : "vies",
                                    check.confirmedBy(),
                                    check.note()))
                    .orElseGet(() ->
                            new CustomerVatNumberResponse(
                                    state.needed() ? "not_checked" : "not_needed",
                                    null,
                                    null,
                                    null,
                                    null));
        }
    }

    private final CustomerVatNumber customerVatNumber;

    CustomerVatNumberController(CustomerVatNumber customerVatNumber) {
        this.customerVatNumber = customerVatNumber;
    }

    @GetMapping("/{id}/vat-number")
    @RequirePermission(Permission.CUSTOMERS_READ)
    @Operation(
            summary = "Get the check of a customer's EU VAT number",
            description =
                    "Only the result of today, because an older one is not enough for 0% VAT.")
    ResponseEntity<CustomerVatNumberResponse> getCustomerVatNumber(
            @Parameter(description = "Customer to read") @PathVariable UUID id) {
        return Problems.respond(
                customerVatNumber.find(id),
                state -> ResponseEntity.ok(CustomerVatNumberResponse.of(state)));
    }

    @PostMapping("/{id}/confirm-vat-number")
    @RequirePermission(Permission.CUSTOMERS_MANAGE)
    @Operation(
            summary = "Confirm a customer's EU VAT number without VIES",
            description =
                    "Counts as a valid result, but only today. A number that VIES has refused today cannot be confirmed. A repeated request changes nothing.")
    ResponseEntity<CustomerVatNumberResponse> confirmCustomerVatNumber(
            @Parameter(description = "Customer with the number") @PathVariable UUID id,
            @RequestBody ConfirmVatNumberRequest request) {
        return Problems.respond(
                customerVatNumber.confirm(id, request.note(), request.version()),
                state -> ResponseEntity.ok(CustomerVatNumberResponse.of(state)));
    }
}
