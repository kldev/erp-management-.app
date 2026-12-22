package erp.invoicing.adapter.web;

import erp.invoicing.application.CreateInvoice;
import erp.invoicing.domain.InvoiceDraft;
import erp.shared.adapter.web.Changes.CreatedResponse;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/invoices")
@Tag(name = "invoices")
class CreateInvoiceController {

    record CreateInvoiceRequest(
            @Schema(description = "Active customer") UUID customerId,
            @Schema(description = "Currency of the whole invoice, also of all prices")
                    String currency,
            @Schema(description = "Last day to pay") LocalDate dueDate,
            @Schema(description = "From 1 to 100 lines") List<InvoiceLineRequest> lines) {

        InvoiceDraft.Input toInput() {
            return new InvoiceDraft.Input(
                    customerId, currency, dueDate, InvoiceLineRequest.toInput(lines));
        }
    }

    private final CreateInvoice createInvoice;

    CreateInvoiceController(CreateInvoice createInvoice) {
        this.createInvoice = createInvoice;
    }

    @PostMapping
    @RequirePermission(Permission.INVOICES_MANAGE)
    @ApiResponse(responseCode = "201", useReturnTypeSchema = true)
    @Operation(
            summary = "Create a draft without an order",
            description =
                    "For example for a service. It never changes the stock, so goods are sold with an order.")
    ResponseEntity<CreatedResponse> createInvoice(@RequestBody CreateInvoiceRequest request) {
        return Problems.respond(
                createInvoice.handle(request.toInput()),
                id ->
                        ResponseEntity.created(URI.create("/api/invoices/" + id))
                                .body(new CreatedResponse(id, 1)));
    }
}
