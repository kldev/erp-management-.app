package erp.reports.adapter.db;

import erp.reports.application.Reports;
import erp.reports.domain.Receivables;
import erp.reports.domain.StockValue;
import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class DbReports implements Reports {

    private final StockValueListView stock;
    private final ReceivableListView receivables;

    DbReports(StockValueListView stock, ReceivableListView receivables) {
        this.stock = stock;
        this.receivables = receivables;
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
                                        new Money(sum.value(), Currency.PLN)))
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
                                new Money(sum.gross(), Currency.PLN)))
                .toList();
    }
}
