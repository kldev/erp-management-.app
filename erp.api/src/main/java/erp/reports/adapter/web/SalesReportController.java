package erp.reports.adapter.web;

import erp.reports.application.ShowSales;
import erp.reports.domain.Sales;
import erp.shared.adapter.web.MoneyBody;
import erp.shared.adapter.web.Problems;
import erp.shared.adapter.web.RequirePermission;
import erp.shared.domain.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
@Tag(name = "reports")
class SalesReportController {

    record SalesReportResponse(
            @Schema(description = "First day of the period") LocalDate from,
            @Schema(description = "Last day of the period") LocalDate to,
            @Schema(description = "Number of invoices") long invoices,
            @Schema(description = "Net total in PLN") MoneyBody net,
            @Schema(description = "VAT in PLN") MoneyBody vat,
            @Schema(description = "Gross total in PLN") MoneyBody gross,
            @Schema(description = "Every month of the period, also without any sales")
                    List<MonthSalesResponse> months,
            @Schema(description = "At most ten customers, from the largest one")
                    List<CustomerSalesResponse> customers,
            @Schema(description = "Net total of the customers who are not listed")
                    MoneyBody otherCustomers,
            @Schema(description = "At most ten products, from the largest one")
                    List<ProductSalesResponse> products,
            @Schema(description = "Net total of the products that are not listed")
                    MoneyBody otherProducts,
            @Schema(description = "Net total of services, which are not in the catalog")
                    MoneyBody services) {

        static SalesReportResponse of(Sales sales) {
            return new SalesReportResponse(
                    sales.period().from(),
                    sales.period().to(),
                    sales.invoices(),
                    MoneyBody.of(sales.net()),
                    MoneyBody.of(sales.vat()),
                    MoneyBody.of(sales.gross()),
                    sales.months().stream().map(MonthSalesResponse::of).toList(),
                    sales.customers().stream().map(CustomerSalesResponse::of).toList(),
                    MoneyBody.of(sales.otherCustomers()),
                    sales.products().stream().map(ProductSalesResponse::of).toList(),
                    MoneyBody.of(sales.otherProducts()),
                    MoneyBody.of(sales.services()));
        }
    }

    record MonthSalesResponse(
            @Schema(description = "First day of the month") LocalDate month,
            @Schema(description = "Net total of the days that belong to the period")
                    MoneyBody net) {

        static MonthSalesResponse of(Sales.Month month) {
            return new MonthSalesResponse(month.month().atDay(1), MoneyBody.of(month.net()));
        }
    }

    record CustomerSalesResponse(
            @Schema(description = "Identifier of the customer") UUID id,
            @Schema(description = "Current name of the customer") String name,
            @Schema(description = "Net total") MoneyBody net) {

        static CustomerSalesResponse of(Sales.Customer customer) {
            return new CustomerSalesResponse(
                    customer.id(), customer.name(), MoneyBody.of(customer.net()));
        }
    }

    record ProductSalesResponse(
            @Schema(description = "SKU from the invoices") String sku,
            @Schema(description = "Name from the invoices") String name,
            @Schema(description = "Pieces sold") long pieces,
            @Schema(description = "Net total") MoneyBody net) {

        static ProductSalesResponse of(Sales.Product product) {
            return new ProductSalesResponse(
                    product.sku(), product.name(), product.pieces(), MoneyBody.of(product.net()));
        }
    }

    private final ShowSales showSales;

    SalesReportController(ShowSales showSales) {
        this.showSales = showSales;
    }

    @GetMapping("/sales")
    @RequirePermission(Permission.REPORTS_READ)
    @Operation(
            summary = "Show the sales of a period",
            description =
                    "Sent and paid invoices by the day of issue, in PLN. The period has at most 366 days. An invoice in EUR counts at its own exchange rate.")
    ResponseEntity<SalesReportResponse> showSales(
            @Parameter(description = "First day of the period") @RequestParam LocalDate from,
            @Parameter(description = "Last day of the period, which also counts") @RequestParam
                    LocalDate to) {
        return Problems.respond(
                showSales.handle(from, to),
                sales -> ResponseEntity.ok(SalesReportResponse.of(sales)));
    }
}
