package erp.sales.adapter.web;

import erp.sales.application.Customers;
import erp.sales.domain.Customer;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.application.Chunk;
import erp.shared.domain.Checks;
import erp.shared.domain.CustomerKind;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Permission;
import erp.shared.domain.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
@Tag(name = "customers")
class CustomerReadController {

    private final Customers customers;

    CustomerReadController(Customers customers) {
        this.customers = customers;
    }

    @GetMapping
    @RequirePermission(Permission.CUSTOMERS_READ)
    @Operation(
            summary = "List customers",
            description =
                    "A page sorted by name and the information whether there is another one, without the total.")
    ResponseEntity<Chunk<CustomerResponse>> listCustomers(
            @Parameter(description = "Part of the name, e-mail or tax number")
                    @RequestParam(required = false)
                    String search,
            @Parameter(description = "Only companies or only persons")
                    @RequestParam(required = false)
                    String kind,
            @Parameter(description = "Only active or only inactive customers")
                    @RequestParam(required = false)
                    Boolean active,
            @Parameter(description = "Page, counted from 0")
                    @RequestParam(defaultValue = "0")
                    @Min(0)
                    @Max(10_000)
                    int page,
            @Parameter(description = "Customers on a page")
                    @RequestParam(defaultValue = "20")
                    @Min(1)
                    @Max(100)
                    int size) {
        return Problems.respond(
                filter(search, kind, active),
                filter ->
                        ResponseEntity.ok(
                                customers.list(filter, page, size).map(CustomerResponse::of)));
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.CUSTOMERS_READ)
    @Operation(summary = "Get a customer")
    ResponseEntity<CustomerResponse> getCustomer(
            @Parameter(description = "Customer to read") @PathVariable UUID id) {
        Result<Customer> found =
                customers
                        .find(id)
                        .map(Result::ok)
                        .orElseGet(() -> Result.refused(GeneralErrors.NOT_FOUND));
        return Problems.respond(
                found, customer -> ResponseEntity.ok(CustomerResponse.of(customer)));
    }

    private static Result<Customers.Filter> filter(String search, String kind, Boolean active) {
        var checks = new Checks();
        var text = isBlank(search) ? null : checks.text("search", search, 200);
        var checkedKind =
                isBlank(kind) ? null : CustomerKind.check(checks, "kind", kind).orElse(null);
        return checks.failed()
                ? checks.refused()
                : Result.ok(new Customers.Filter(text, checkedKind, active));
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
