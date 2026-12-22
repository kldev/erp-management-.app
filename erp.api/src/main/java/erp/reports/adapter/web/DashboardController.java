package erp.reports.adapter.web;

import erp.reports.application.Dashboard;
import erp.reports.application.ShowDashboard;
import erp.shared.adapter.web.MoneyBody;
import erp.shared.adapter.web.SignedIn;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "reports")
class DashboardController {

    record DashboardResponse(
            @Schema(description = "Pending orders. Null without `orders.manage`.", nullable = true)
                    Long ordersToShip,
            @Schema(
                            description = "Products low on stock. Null without `catalog.read`.",
                            nullable = true)
                    Long productsLowOnStock,
            @Schema(
                            description =
                                    "Submitted purchases, also the own ones. Null without `purchases.approve`.",
                            nullable = true)
                    Long purchasesToApprove,
            @Schema(
                            description = "Approved purchases. Null without `purchases.receive`.",
                            nullable = true)
                    Long purchasesToReceive,
            @Schema(
                            description =
                                    "Orders without an invoice, except the cancelled ones. Null without `invoices.manage`.",
                            nullable = true)
                    Long ordersToInvoice,
            @Schema(
                            description = "Drafts of invoices. Null without `invoices.manage`.",
                            nullable = true)
                    Long invoiceDrafts,
            @Schema(
                            description =
                                    "Unpaid invoices after the due date. Null without `invoices.read`.")
                    OverdueInvoicesResponse overdueInvoices,
            @Schema(
                            description =
                                    "Invoices with 0% VAT without evidence of export. Null without `invoices.manage`.",
                            nullable = true)
                    Long invoicesWithoutEvidence,
            @Schema(
                            description =
                                    "Net sales of the current month in PLN. Null without `reports.read`.")
                    MoneyBody salesThisMonth) {

        static DashboardResponse of(Dashboard dashboard) {
            var overdue = dashboard.overdueInvoices();
            return new DashboardResponse(
                    dashboard.ordersToShip(),
                    dashboard.productsLowOnStock(),
                    dashboard.purchasesToApprove(),
                    dashboard.purchasesToReceive(),
                    dashboard.ordersToInvoice(),
                    dashboard.invoiceDrafts(),
                    overdue == null
                            ? null
                            : new OverdueInvoicesResponse(
                                    overdue.count(), MoneyBody.of(overdue.gross())),
                    dashboard.invoicesWithoutEvidence(),
                    MoneyBody.ofNullable(dashboard.salesThisMonth()));
        }
    }

    record OverdueInvoicesResponse(
            @Schema(description = "Number of invoices") long count,
            @Schema(description = "Gross total in PLN") MoneyBody gross) {}

    private final ShowDashboard showDashboard;

    DashboardController(ShowDashboard showDashboard) {
        this.showDashboard = showDashboard;
    }

    @GetMapping("/dashboard")
    @SignedIn
    @Operation(
            summary = "Show what waits for the signed-in person",
            description =
                    "Each number is the number of rows on a list. What the person may not see is null.")
    DashboardResponse showDashboard() {
        return DashboardResponse.of(showDashboard.handle());
    }
}
