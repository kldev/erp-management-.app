package erp.reports.adapter.db;

import erp.reports.application.Reports;
import erp.reports.domain.Period;
import erp.reports.domain.Receivables;
import erp.reports.domain.Sales;
import erp.reports.domain.StockValue;
import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Component
class DbReports implements Reports {

    private static final Limit LARGEST = Limit.of(Sales.LARGEST);

    private final SalesLineView sales;
    private final StockValueListView stock;
    private final ReceivableListView receivables;

    DbReports(SalesLineView sales, StockValueListView stock, ReceivableListView receivables) {
        this.sales = sales;
        this.stock = stock;
        this.receivables = receivables;
    }

    /** One snapshot for all the queries, so the tables add up to the sum. */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Sales sales(Period period) {
        var from = period.from();
        var to = period.to();
        var totals = sales.sum(from, to);
        return new Sales(
                period,
                totals.invoices(),
                pln(totals.net()),
                pln(totals.vat()),
                sales.sumByMonth(from, to).stream()
                        .collect(
                                Collectors.toMap(
                                        sum -> YearMonth.of(sum.year(), sum.month()),
                                        sum -> pln(sum.net()))),
                sales.sumByCustomer(from, to, LARGEST).stream()
                        .map(sum -> new Sales.Customer(sum.id(), sum.name(), pln(sum.net())))
                        .toList(),
                sales.sumByProduct(from, to, LARGEST).stream()
                        .map(sum ->
                                new Sales.Product(
                                        sum.sku(), sum.name(), sum.pieces(), pln(sum.net())))
                        .toList(),
                pln(totals.services()));
    }

    @Override
    @Transactional(readOnly = true)
    public Money netSales(Period period) {
        return pln(sales.sum(period.from(), period.to()).net());
    }

    @Override
    public StockValue stockValue() {
        return new StockValue(
                stock.sumByCategory().stream()
                        .map(sum ->
                                new StockValue.Category(
                                        sum.id(),
                                        sum.name(),
                                        sum.products(),
                                        sum.pieces(),
                                        pln(sum.value())))
                        .toList());
    }

    @Override
    public List<Receivables.Due> dues() {
        return receivables.sumByCustomerAndDueDate().stream()
                .map(sum ->
                        new Receivables.Due(
                                sum.customerId(),
                                sum.customerName(),
                                sum.dueDate(),
                                pln(sum.gross())))
                .toList();
    }

    private static Money pln(BigDecimal amount) {
        return new Money(amount, Currency.PLN);
    }
}
