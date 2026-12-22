package erp.reports.adapter.db;

import erp.reports.application.Reports;
import erp.reports.domain.StockValue;
import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import org.springframework.stereotype.Component;

@Component
class DbReports implements Reports {

    private final StockValueListView stock;

    DbReports(StockValueListView stock) {
        this.stock = stock;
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
}
