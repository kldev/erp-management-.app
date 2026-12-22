package erp.reports.adapter.web;

import erp.reports.application.ShowReceivables;
import erp.reports.domain.Overdue;
import erp.reports.domain.Receivables;
import erp.shared.adapter.web.MoneyBody;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
@Tag(name = "reports")
class ReceivablesController {

    record ReceivablesResponse(
            @Schema(description = "Day in Poland on which the time since the due date was counted")
                    LocalDate day,
            @Schema(description = "Amounts of all customers") ReceivableAmountsResponse amounts,
            @Schema(
                            description =
                                    "Customers who have to pay, from the largest amount after its due date")
                    List<ReceivableCustomerResponse> customers) {

        static ReceivablesResponse of(Receivables receivables) {
            return new ReceivablesResponse(
                    receivables.day(),
                    ReceivableAmountsResponse.of(receivables.total()),
                    receivables.customers().stream().map(ReceivableCustomerResponse::of).toList());
        }
    }

    record ReceivableCustomerResponse(
            @Schema(description = "Identifier of the customer") UUID id,
            @Schema(description = "Current name of the customer") String name,
            @Schema(description = "Amounts of this customer") ReceivableAmountsResponse amounts) {

        static ReceivableCustomerResponse of(Receivables.Customer customer) {
            return new ReceivableCustomerResponse(
                    customer.id(),
                    customer.name(),
                    ReceivableAmountsResponse.of(customer.amounts()));
        }
    }

    /** Gross amounts in PLN. */
    record ReceivableAmountsResponse(
            @Schema(description = "All together") MoneyBody total,
            @Schema(description = "Before the due date or on it") MoneyBody notOverdue,
            @Schema(description = "From 1 to 30 days after the due date") MoneyBody upTo30Days,
            @Schema(description = "From 31 to 60 days after the due date") MoneyBody upTo60Days,
            @Schema(description = "From 61 to 90 days after the due date") MoneyBody upTo90Days,
            @Schema(description = "More than 90 days after the due date") MoneyBody longer) {

        static ReceivableAmountsResponse of(Receivables.Amounts amounts) {
            return new ReceivableAmountsResponse(
                    MoneyBody.of(amounts.total()),
                    MoneyBody.of(amounts.in(Overdue.NOT_YET)),
                    MoneyBody.of(amounts.in(Overdue.UP_TO_30_DAYS)),
                    MoneyBody.of(amounts.in(Overdue.UP_TO_60_DAYS)),
                    MoneyBody.of(amounts.in(Overdue.UP_TO_90_DAYS)),
                    MoneyBody.of(amounts.in(Overdue.LONGER)));
        }
    }

    private final ShowReceivables showReceivables;

    ReceivablesController(ShowReceivables showReceivables) {
        this.showReceivables = showReceivables;
    }

    @GetMapping("/receivables")
    @RequirePermission(Permission.REPORTS_READ)
    @Operation(
            summary = "Show unpaid invoices by the time since the due date",
            description =
                    "Gross amounts of sent invoices in PLN. An invoice in EUR counts at its own exchange rate.")
    ReceivablesResponse showReceivables() {
        return ReceivablesResponse.of(showReceivables.handle());
    }
}
