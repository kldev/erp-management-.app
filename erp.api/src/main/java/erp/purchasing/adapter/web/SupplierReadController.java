package erp.purchasing.adapter.web;

import erp.purchasing.application.Suppliers;
import erp.purchasing.domain.Supplier;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.application.Chunk;
import erp.shared.domain.Checks;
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
@RequestMapping("/api/suppliers")
@Tag(name = "suppliers")
class SupplierReadController {

    private final Suppliers suppliers;

    SupplierReadController(Suppliers suppliers) {
        this.suppliers = suppliers;
    }

    @GetMapping
    @RequirePermission(Permission.SUPPLIERS_MANAGE)
    @Operation(
            summary = "List suppliers",
            description =
                    "A page sorted by name and the information whether there is another one, without the total.")
    ResponseEntity<Chunk<SupplierResponse>> listSuppliers(
            @Parameter(description = "Part of the name, e-mail or tax number")
                    @RequestParam(required = false)
                    String search,
            @Parameter(description = "Only active or only inactive suppliers")
                    @RequestParam(required = false)
                    Boolean active,
            @Parameter(description = "Page, counted from 0")
                    @RequestParam(defaultValue = "0")
                    @Min(0)
                    @Max(10_000)
                    int page,
            @Parameter(description = "Suppliers on a page")
                    @RequestParam(defaultValue = "20")
                    @Min(1)
                    @Max(100)
                    int size) {
        return Problems.respond(
                filter(search, active),
                filter ->
                        ResponseEntity.ok(
                                suppliers.list(filter, page, size).map(SupplierResponse::of)));
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.SUPPLIERS_MANAGE)
    @Operation(summary = "Get a supplier")
    ResponseEntity<SupplierResponse> getSupplier(
            @Parameter(description = "Supplier to read") @PathVariable UUID id) {
        Result<Supplier> found =
                suppliers
                        .find(id)
                        .map(Result::ok)
                        .orElseGet(() -> Result.refused(GeneralErrors.NOT_FOUND));
        return Problems.respond(
                found, supplier -> ResponseEntity.ok(SupplierResponse.of(supplier)));
    }

    private static Result<Suppliers.Filter> filter(String search, Boolean active) {
        var checks = new Checks();
        var text = isBlank(search) ? null : checks.text("search", search, 200);
        return checks.failed() ? checks.refused() : Result.ok(new Suppliers.Filter(text, active));
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
