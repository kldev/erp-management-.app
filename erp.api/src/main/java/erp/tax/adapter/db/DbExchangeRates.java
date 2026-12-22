package erp.tax.adapter.db;

import erp.shared.domain.Currency;
import erp.shared.domain.ExchangeRate;
import erp.tax.application.SavedExchangeRates;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class DbExchangeRates implements SavedExchangeRates {

    private final ExchangeRateListView rows;
    private final JdbcClient db;

    DbExchangeRates(ExchangeRateListView rows, @Qualifier("writeJdbc") JdbcClient db) {
        this.rows = rows;
        this.db = db;
    }

    @Override
    public Optional<ExchangeRate> find(LocalDate documentDay, Currency currency) {
        return rows.findById(new ExchangeRateListRow.Key(currency.name(), documentDay))
                .map(row -> new ExchangeRate(currency, row.rate, row.tableNumber, row.publishedOn));
    }

    @Override
    public void save(LocalDate documentDay, ExchangeRate rate) {
        db.sql("call app.exchange_rate_save(?, ?, ?, ?, ?)")
                .params(
                        rate.currency().name(),
                        documentDay,
                        rate.rate(),
                        rate.table(),
                        rate.publishedOn())
                .update();
    }
}
